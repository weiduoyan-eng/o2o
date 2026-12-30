package com.o2o.geo.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.geo.dto.RouteResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 核心选仓：围栏覆盖 + 营业中 + 目标商品全部有库存 三重过滤，按距离择优。
 */
@Service
public class WarehouseRouteService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("H:mm");
    private static final double EARTH_RADIUS_M = 6371000.0;

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public WarehouseRouteService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public RouteResponse route(BigDecimal lng, BigDecimal lat, String skuIds) {
        List<String> requested = Arrays.stream((skuIds == null ? "" : skuIds).split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
        if (skuIds != null && requested.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "skuIds is required");
        }

        List<Warehouse> warehouses = jdbc.query(
                "SELECT id, name, lng, lat, radius, business_hours FROM t_warehouse "
                        + "WHERE deleted = 0 AND status = 'ONLINE' AND audit_result = 'PASS'",
                (rs, n) -> new Warehouse(rs.getLong("id"), rs.getString("name"),
                        rs.getBigDecimal("lng"), rs.getBigDecimal("lat"),
                        rs.getInt("radius"), rs.getString("business_hours")));

        LocalTime now = LocalTime.now(java.time.ZoneId.of("Asia/Shanghai"));
        List<Candidate> candidates = new ArrayList<>();

        for (Warehouse w : warehouses) {
            // 过滤 2：营业中（状态已在 SQL 过滤，此处校验营业时段）
            if (!isOpen(w.businessHours(), now)) {
                continue;
            }

            double distanceM = haversineMeters(lng.doubleValue(), lat.doubleValue(),
                    w.lng().doubleValue(), w.lat().doubleValue());
            if (distanceM > w.radius()) {
                continue;
            }

            // 过滤 1：围栏覆盖（射线法，任一启用围栏命中即可）
            List<List<double[]>> fences = jdbc.query(
                    "SELECT polygon_json FROM t_fence WHERE warehouse_id = ? AND enabled = 1 AND deleted = 0",
                    (rs, n) -> parsePolygon(rs.getString("polygon_json")),
                    w.id());
            boolean covered = fences.stream()
                    .anyMatch(polygon -> pointInPolygon(lng.doubleValue(), lat.doubleValue(), polygon));
            if (!covered) {
                continue;
            }

            // 过滤 3：目标商品全部有可售库存
            Map<String, Integer> stock = new HashMap<>();
            jdbc.query("SELECT sku_id, available FROM t_inventory WHERE warehouse_id = ? AND available > 0",
                    (RowCallbackHandler) rs -> stock.put(rs.getString("sku_id"), rs.getInt("available")),
                    w.id());
            if (stock.isEmpty() || !stock.keySet().containsAll(requested)) {
                continue;
            }

            candidates.add(new Candidate(w, distanceM / 1000.0, stock));
        }

        if (candidates.isEmpty()) {
            throw new BizException(ErrorCode.NO_AVAILABLE_WAREHOUSE, "NO_AVAILABLE_WAREHOUSE");
        }

        Candidate best = candidates.stream()
                .min(Comparator.comparingDouble(Candidate::distanceKm))
                .orElseThrow();

        double distanceKm = Math.round(best.distanceKm() * 10) / 10.0;
        int etaMinutes = (int) Math.min(60, Math.max(20, Math.round(12 + best.distanceKm() * 8)));
        String etaText = "下单立即" + (int) (Math.ceil(etaMinutes / 10.0) * 10) + "分钟送达";
        String deliveryFee = best.distanceKm() <= 3 ? "5.00" : "8.00";

        return new RouteResponse(
                String.valueOf(best.warehouse().id()),
                best.warehouse().name(),
                distanceKm,
                etaMinutes,
                etaText,
                best.stock().keySet().stream().sorted().toList(),
                deliveryFee,
                "29.00"
        );
    }

    public static boolean isOpen(String hours, LocalTime now) {
        if (hours == null || !hours.contains("-")) {
            return true;
        }
        String[] parts = hours.split("-", 2);
        try {
            LocalTime start = LocalTime.parse(parts[0].trim(), TIME_FMT);
            LocalTime end = LocalTime.parse(parts[1].trim(), TIME_FMT);
            if (!end.isAfter(start)) {
                return !now.isBefore(start) || !now.isAfter(end);
            }
            return !now.isBefore(start) && !now.isAfter(end);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private List<double[]> parsePolygon(String json) {
        try {
            List<List<Double>> raw = objectMapper.readValue(json, new TypeReference<>() {});
            return raw.stream().map(p -> new double[]{p.get(0), p.get(1)}).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    private boolean pointInPolygon(double x, double y, List<double[]> polygon) {
        boolean inside = false;
        for (int i = 0, j = polygon.size() - 1; i < polygon.size(); j = i++) {
            double xi = polygon.get(i)[0], yi = polygon.get(i)[1];
            double xj = polygon.get(j)[0], yj = polygon.get(j)[1];
            boolean intersect = ((yi > y) != (yj > y))
                    && (x < (xj - xi) * (y - yi) / (yj - yi) + xi);
            if (intersect) {
                inside = !inside;
            }
        }
        return inside;
    }

    public static double haversineMeters(double lng1, double lat1, double lng2, double lat2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private record Warehouse(long id, String name, BigDecimal lng, BigDecimal lat,
                             int radius, String businessHours) {}

    private record Candidate(Warehouse warehouse, double distanceKm, Map<String, Integer> stock) {}
}
