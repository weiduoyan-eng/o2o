package com.o2o.trade.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 配送回调事务处理：配送单状态机推进、轨迹点追加，SIGNED 时驱动订单至 COMPLETED 并触发清分。
 * 与回调日志的幂等认领分离，便于异常单独落库告警。
 */
@Service
public class DeliveryCallbackApplyService {

    private static final DateTimeFormatter AT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Map<String, Integer> STATUS_RANK = Map.of(
            "CREATED", 0, "WAIT_ACCEPT", 1, "ACCEPTED", 2,
            "PICKED", 3, "DELIVERING", 4, "SIGNED", 5);
    private static final List<String> TERMINAL = List.of("SIGNED", "CANCELLED");

    private final JdbcTemplate jdbc;
    private final StatusLogRecorder recorder;
    private final ObjectMapper objectMapper;
    private final ConfirmReceiptService confirmReceiptService;

    public DeliveryCallbackApplyService(JdbcTemplate jdbc, ObjectMapper objectMapper,
                                        ConfirmReceiptService confirmReceiptService, StatusLogRecorder recorder) {
        this.recorder = recorder;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.confirmReceiptService = confirmReceiptService;
    }

    @Transactional
    public void apply(long logId, String deliveryNo, String status, String occurredAt,
                      Double lng, Double lat, String rawJson) {
        List<DeliveryRow> rows = jdbc.query(
                "SELECT order_no, status, track_json, rider_name, rider_phone FROM t_delivery WHERE delivery_no = ? FOR UPDATE",
                (rs, n) -> new DeliveryRow(rs.getString("order_no"), rs.getString("status"),
                        rs.getString("track_json"), rs.getString("rider_name"), rs.getString("rider_phone")),
                deliveryNo);
        if (rows.isEmpty()) {
            markIgnored(logId, "DELIVERY_NOT_FOUND", null, rawJson);
            return;
        }
        DeliveryRow delivery = rows.get(0);
        boolean locationUpdate = status.equals(delivery.status()) && "DELIVERING".equals(status)
                && lng != null && lat != null;
        if (!locationUpdate && !canTransition(delivery.status(), status)) {
            markIgnored(logId, "DELIVERY_STATE_CONFLICT", delivery.orderNo(), rawJson);
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> track = parseTrack(delivery.trackJson());
        if (lng != null && lat != null) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("lng", lng);
            point.put("lat", lat);
            point.put("at", parseAt(occurredAt, now));
            track.add(point);
            track.sort(java.util.Comparator.comparing(item -> String.valueOf(item.get("at"))));
            if (track.size()>200) track.subList(0,track.size()-200).clear();
        }
        String trackJson = toJson(track);
        String riderName = delivery.riderName();
        String riderPhone = delivery.riderPhone();

        int updated = jdbc.update(
                "UPDATE t_delivery SET status = ?, track_json = ?, rider_name = ?, rider_phone = ?, "
                        + "updated_at = ? WHERE delivery_no = ? AND status = ?",
                status, trackJson, riderName, riderPhone, Timestamp.valueOf(now), deliveryNo, delivery.status());
        if (updated != 1) {
            markIgnored(logId, "DELIVERY_STATE_CONFLICT", delivery.orderNo(), rawJson);
            return;
        }

        String reason = "DELIVERY_" + status;
        if (!locationUpdate && !"CANCELLED".equals(status) && !"SIGNED".equals(status)) {
            String from = switch (status) {
                case "ACCEPTED" -> "WAIT_ACCEPT";
                case "PICKED" -> "PICKING";
                default -> "WAIT_PICKUP";
            };
            String to = switch (status) {
                case "ACCEPTED" -> "PICKING";
                case "PICKED" -> "WAIT_PICKUP";
                default -> "DELIVERING";
            };
            int moved = jdbc.update("UPDATE t_order SET status=? WHERE order_no=? AND status=?",
                    to, delivery.orderNo(), from);
            if (moved == 1) {
                recorder.record(delivery.orderNo(),from,to,"RIDER",reason);
            } else if (!to.equals(recorder.statusOf(delivery.orderNo()))) {
                throw new com.o2o.common.BizException(com.o2o.common.ErrorCode.INVALID_STATE_TRANSITION);
            }
        }
        if ("SIGNED".equals(status)) {
            // 骑手签收回调驱动订单完成，按订单快照比例触发清分（与接口 24 共用清分逻辑）
            confirmReceiptService.completeFromCallback(delivery.orderNo());
            reason = "ORDER_COMPLETED_WITH_SETTLEMENT";
        }
        jdbc.update("UPDATE t_callback_log SET status = 'APPLIED', reason = ?, order_no = ?, "
                        + "raw_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                reason, delivery.orderNo(), rawJson, logId);
    }

    private void markIgnored(long logId, String reason, String orderNo, String rawJson) {
        jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'IGNORED', reason = ?, order_no = ?, "
                        + "raw_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                reason, orderNo, rawJson, logId);
    }

    private static boolean canTransition(String current, String target) {
        if (TERMINAL.contains(current)) {
            return false;
        }
        if ("CANCELLED".equals(target)) {
            return true;
        }
        Integer from = STATUS_RANK.get(current);
        Integer to = STATUS_RANK.get(target);
        return from != null && to != null && to == from + 1;
    }

    private List<Map<String, Object>> parseTrack(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return new ArrayList<>(objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {}));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static String parseAt(String raw, LocalDateTime fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback.format(AT_FMT);
        }
        try {
            return LocalDateTime.parse(raw.trim(), AT_FMT).format(AT_FMT);
        } catch (DateTimeParseException e) {
            return fallback.format(AT_FMT);
        }
    }

    private record DeliveryRow(String orderNo, String status, String trackJson,
                               String riderName, String riderPhone) {}
}
