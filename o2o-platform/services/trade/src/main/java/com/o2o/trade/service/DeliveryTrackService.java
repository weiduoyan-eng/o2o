package com.o2o.trade.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.DeliveryTrackResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GET /api/v1/deliveries/{deliveryNo}/track · C 端骑手实时轨迹与预计送达倒计时。
 * 仅允许配送单所属订单的下单用户查询；轨迹点优先读取 t_delivery.track_json，
 * 开发态样例若尚未产生真实轨迹回调，则按当前时间与 ETA 动态插值生成演示打点。
 */
@Service
public class DeliveryTrackService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> FINISHED_STATUS = Set.of("SIGNED", "COMPLETED", "CANCELLED");
    private static final Set<String> MOVING_STATUS = Set.of("PICKED", "WAIT_PICKUP", "DELIVERING");
    private static final double PICKUP_LNG = 113.950;
    private static final double PICKUP_LAT = 22.540;
    private static final double DROP_LNG = 113.964;
    private static final double DROP_LAT = 22.532;

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public DeliveryTrackService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public DeliveryTrackResponse track(String deliveryNo, String userId) {
        if (userId == null || userId.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "login required");
        }
        if (deliveryNo == null || deliveryNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "deliveryNo is required");
        }
        String no = deliveryNo.trim();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT d.delivery_no, d.order_no, d.status, d.rider_name, d.rider_phone, "
                        + "d.track_json, d.eta_minutes, d.eta_at, d.created_at, o.user_id "
                        + "FROM t_delivery d JOIN t_order o ON o.order_no = d.order_no "
                        + "WHERE d.delivery_no = ?",
                no);
        if (rows.isEmpty() || !userId.equals(str(rows.get(0).get("user_id")))) {
            throw new BizException(ErrorCode.NOT_FOUND, "delivery not found: " + no);
        }
        Map<String, Object> row = rows.get(0);
        String status = str(row.get("status"));
        LocalDateTime now = LocalDateTime.now();
        int etaMinutes = row.get("eta_minutes") == null ? 28 : ((Number) row.get("eta_minutes")).intValue();
        LocalDateTime etaAt = toDateTime(row.get("eta_at"));
        if (etaAt == null) {
            LocalDateTime createdAt = toDateTime(row.get("created_at"));
            etaAt = createdAt == null ? now.plusMinutes(etaMinutes) : createdAt.plusMinutes(etaMinutes);
        }
        int remainMinutes = FINISHED_STATUS.contains(status)
                ? 0
                : Math.max(0, (int) Math.ceil(Duration.between(now, etaAt).toSeconds() / 60.0));

        List<DeliveryTrackResponse.TrackPoint> track = parseTrack(str(row.get("track_json")));
        if (track.isEmpty() && MOVING_STATUS.contains(status)) {
            track = demoTrack(now, etaMinutes, remainMinutes);
        }

        DeliveryTrackResponse.Location currentLocation = null;
        if (!track.isEmpty()) {
            DeliveryTrackResponse.TrackPoint last = track.get(track.size() - 1);
            currentLocation = new DeliveryTrackResponse.Location(last.lng(), last.lat());
        } else if (FINISHED_STATUS.contains(status)) {
            currentLocation = new DeliveryTrackResponse.Location(DROP_LNG, DROP_LAT);
        } else {
            currentLocation = new DeliveryTrackResponse.Location(PICKUP_LNG, PICKUP_LAT);
        }

        DeliveryTrackResponse.Rider rider = new DeliveryTrackResponse.Rider(
                str(row.get("rider_name")), str(row.get("rider_phone")));
        return new DeliveryTrackResponse(no, status, rider, currentLocation, remainMinutes,
                etaAt.format(TS_FMT), track);
    }

    private List<DeliveryTrackResponse.TrackPoint> parseTrack(String json) {
        List<DeliveryTrackResponse.TrackPoint> points = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return points;
        }
        try {
            JsonNode arr = objectMapper.readTree(json);
            if (arr.isArray()) {
                for (JsonNode node : arr) {
                    points.add(new DeliveryTrackResponse.TrackPoint(
                            node.path("lng").asDouble(), node.path("lat").asDouble(),
                            node.path("at").asText(null)));
                }
            }
        } catch (Exception ignored) {
            points.clear();
        }
        return points;
    }

    /** 开发态无真实轨迹上报时，根据倒计时进度沿取送路线插值 4 个动态打点 */
    private List<DeliveryTrackResponse.TrackPoint> demoTrack(LocalDateTime now, int etaMinutes, int remainMinutes) {
        double total = Math.max(1, etaMinutes);
        double progress = Math.max(0.55, Math.min(0.92, 1.0 - remainMinutes / total));
        double[] ratios = {0.05, progress * 0.35, progress * 0.70, progress};
        int[] offsets = {12, 8, 4, 0};
        List<DeliveryTrackResponse.TrackPoint> points = new ArrayList<>();
        for (int i = 0; i < ratios.length; i++) {
            double r = ratios[i];
            points.add(new DeliveryTrackResponse.TrackPoint(
                    round(PICKUP_LNG + (DROP_LNG - PICKUP_LNG) * r),
                    round(PICKUP_LAT + (DROP_LAT - PICKUP_LAT) * r),
                    now.minusMinutes(offsets[i]).format(TS_FMT)));
        }
        return points;
    }

    private static double round(double v) {
        return Math.round(v * 1_000_000.0) / 1_000_000.0;
    }

    private static LocalDateTime toDateTime(Object value) {
        if (value instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt;
        }
        return null;
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }
}
