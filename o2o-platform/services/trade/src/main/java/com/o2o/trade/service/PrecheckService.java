package com.o2o.trade.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.PrecheckRequest;
import com.o2o.trade.dto.PrecheckResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 下单预校验：价格、库存、配送费、优惠、归属仓库，全程只读不锁库存。
 * 仓库筛选与 geo 核心选仓一致：ONLINE+PASS、营业中、半径内、围栏覆盖、目标 SKU 库存足额。
 */
@Service
public class PrecheckService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("H:mm");
    private static final double EARTH_RADIUS_M = 6371000.0;
    private static final BigDecimal FREE_DELIVERY_THRESHOLD = new BigDecimal("29.00");
    private static final BigDecimal NEAR_DELIVERY_FEE = new BigDecimal("5.00");
    private static final BigDecimal FAR_DELIVERY_FEE = new BigDecimal("8.00");
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public PrecheckService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public PrecheckResponse precheck(PrecheckRequest request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()
                || request.getLng() == null || request.getLat() == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "items, lng and lat are required");
        }
        double lng = request.getLng().doubleValue();
        double lat = request.getLat().doubleValue();
        if (lng < -180 || lng > 180 || lat < -90 || lat > 90) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid lng/lat");
        }

        Map<String, Integer> qtyBySku = new LinkedHashMap<>();
        for (PrecheckRequest.CartItem item : request.getItems()) {
            if (item == null || item.getSkuId() == null || item.getSkuId().isBlank()
                    || item.getQty() == null || item.getQty() < 1) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "each item requires skuId and qty >= 1");
            }
            try {
                qtyBySku.merge(item.getSkuId().trim(), item.getQty(), Math::addExact);
            } catch (ArithmeticException overflow) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "Total quantity exceeds integer range");
            }
        }

        Map<String, BigDecimal> prices = loadPrices(qtyBySku.keySet());
        BigDecimal amount = ZERO;
        for (Map.Entry<String, Integer> entry : qtyBySku.entrySet()) {
            BigDecimal price = prices.get(entry.getKey());
            if (price == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "unknown skuId: " + entry.getKey());
            }
            amount = amount.add(price.multiply(BigDecimal.valueOf(entry.getValue())));
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);

        List<Warehouse> warehouses = jdbc.query(
                "SELECT id, name, lng, lat, radius, business_hours FROM t_warehouse "
                        + "WHERE deleted = 0 AND status = 'ONLINE' AND audit_result = 'PASS'",
                (rs, n) -> new Warehouse(rs.getLong("id"), rs.getString("name"),
                        rs.getBigDecimal("lng"), rs.getBigDecimal("lat"),
                        rs.getInt("radius"), rs.getString("business_hours")));

        LocalTime now = LocalTime.now();
        List<Candidate> locationCandidates = new ArrayList<>();
        for (Warehouse w : warehouses) {
            if (!isOpen(w.businessHours(), now)) {
                continue;
            }
            double distanceKm = haversineMeters(lng, lat, w.lng().doubleValue(), w.lat().doubleValue()) / 1000.0;
            if (distanceKm * 1000 > w.radius()) {
                continue;
            }
            boolean covered = jdbc.query(
                    "SELECT polygon_json FROM t_fence WHERE warehouse_id = ? AND enabled = 1 AND deleted = 0",
                    (rs, n) -> parsePolygon(rs.getString("polygon_json")), w.id())
                    .stream().anyMatch(polygon -> pointInPolygon(lng, lat, polygon));
            if (covered) {
                locationCandidates.add(new Candidate(w, distanceKm));
            }
        }
        if (locationCandidates.isEmpty()) {
            throw new BizException(ErrorCode.NO_AVAILABLE_WAREHOUSE, "NO_AVAILABLE_WAREHOUSE");
        }

        List<Candidate> stockCandidates = new ArrayList<>();
        for (Candidate c : locationCandidates) {
            Map<String, Integer> stock = new HashMap<>();
            jdbc.query("SELECT sku_id, available FROM t_inventory WHERE warehouse_id = ? AND available > 0",
                    (RowCallbackHandler) rs -> stock.put(rs.getString("sku_id"), rs.getInt("available")),
                    c.warehouse().id());
            boolean enough = qtyBySku.entrySet().stream()
                    .allMatch(e -> stock.getOrDefault(e.getKey(), 0) >= e.getValue());
            if (enough) {
                stockCandidates.add(c);
            }
        }
        if (stockCandidates.isEmpty()) {
            throw new BizException(ErrorCode.INSUFFICIENT_STOCK, "INSUFFICIENT_STOCK");
        }

        Candidate best = stockCandidates.stream()
                .min(Comparator.comparingDouble(Candidate::distanceKm))
                .orElseThrow();
        double distanceKm = Math.round(best.distanceKm() * 10) / 10.0;
        int etaMinutes = (int) Math.min(60, Math.max(20, Math.round(12 + best.distanceKm() * 8)));
        String etaText = "下单立即" + (int) (Math.ceil(etaMinutes / 10.0) * 10) + "分钟送达";
        BigDecimal deliveryFee = amount.compareTo(FREE_DELIVERY_THRESHOLD) >= 0
                ? ZERO : (distanceKm <= 3 ? NEAR_DELIVERY_FEE : FAR_DELIVERY_FEE);
        BigDecimal payAmount = amount.add(deliveryFee).subtract(ZERO).setScale(2, RoundingMode.HALF_UP);

        return new PrecheckResponse(true, String.valueOf(best.warehouse().id()), best.warehouse().name(),
                etaText, deliveryFee.toPlainString(), amount.toPlainString(),
                ZERO.toPlainString(), payAmount.toPlainString());
    }

    private Map<String, BigDecimal> loadPrices(Iterable<String> skuIds) {
        List<String> ids = new ArrayList<>();
        skuIds.forEach(ids::add);
        String placeholders = String.join(",", ids.stream().map(s -> "?").toList());
        Map<String, BigDecimal> prices = new HashMap<>();
        jdbc.query("SELECT sku_id, price FROM t_sku WHERE sku_id IN (" + placeholders + ") AND status = 'ON_SALE'",
                (RowCallbackHandler) rs -> prices.put(rs.getString("sku_id"), rs.getBigDecimal("price")),
                ids.toArray());
        return prices;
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

    private static boolean isOpen(String hours, LocalTime now) {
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

    private static double haversineMeters(double lng1, double lat1, double lng2, double lat2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private record Warehouse(long id, String name, BigDecimal lng, BigDecimal lat,
                             int radius, String businessHours) {}

    private record Candidate(Warehouse warehouse, double distanceKm) {}
}
