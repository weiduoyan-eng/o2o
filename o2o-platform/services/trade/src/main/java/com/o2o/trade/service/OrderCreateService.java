package com.o2o.trade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.DeliveryPoint;
import com.o2o.trade.dto.OrderCreateRequest;
import com.o2o.trade.dto.OrderData;
import com.o2o.trade.dto.SplitRatio;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 核心下单：幂等键持久化去重 + 数据库事务条件更新原子预占库存 + 价格/补贴/分账比例快照。
 * 开发态以事务行锁与 UPDATE ... WHERE available >= qty 实现原子预占，生产态可替换为 Redis 锁 + Lua。
 */
@Service
public class OrderCreateService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final BigDecimal SUBSIDY = new BigDecimal("5.00");
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final SplitRatio FIXED_SPLIT_RATIO = new SplitRatio(
            new BigDecimal("0.20"), new BigDecimal("0.05"), new BigDecimal("0.75"));

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final StatusLogRecorder statusLogRecorder;
    private final int payTimeoutSeconds;
    private final PrecheckService precheck;

    public OrderCreateService(JdbcTemplate jdbc, ObjectMapper objectMapper, StatusLogRecorder statusLogRecorder,
                              PrecheckService precheck,
                              @Value("${o2o.order.pay-timeout-seconds:600}") int payTimeoutSeconds) {
        this.jdbc = jdbc;
        this.precheck = precheck;
        this.objectMapper = objectMapper;
        this.statusLogRecorder = statusLogRecorder;
        this.payTimeoutSeconds = payTimeoutSeconds;
    }

    @Transactional
    public OrderCreateOutcome create(OrderCreateRequest request, String idempotencyKey, String userId) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()
                || request.getWarehouseId() == null || request.getWarehouseId().isBlank()
                || request.getAddress() == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "items, warehouseId and address are required");
        }
        long warehouseId;
        try {
            warehouseId = Long.parseLong(request.getWarehouseId().trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid warehouseId");
        }
        if (request.getGreetingCard() != null
                && (request.getGreetingCard().isBlank() || request.getGreetingCard().codePointCount(0, request.getGreetingCard().length()) > 20)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "greetingCard must be 1-20 chars");
        }

        Map<String, Integer> qtyBySku = new LinkedHashMap<>();
        for (OrderCreateRequest.CartItem item : request.getItems()) {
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

        OrderData existing = findByIdempotencyKey(idempotencyKey);
        if (existing != null) {
            return new OrderCreateOutcome(true, existing);
        }

        String greeting = request.getGreetingCard();
        if (request.getGreetingCardId() != null) {
            if (greeting != null) throw new BizException(ErrorCode.INVALID_PARAMETER,"Provide only one greeting card source");
            var cards = jdbc.queryForList("SELECT content FROM t_greeting_card WHERE card_id=? AND user_id=?",
                    String.class,request.getGreetingCardId(),userId);
            if (cards.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND,"Greeting card not found");
            greeting = cards.get(0);
        }

        double distanceKm = precheck.requireServiceable(warehouseId, request.getAddress());

        Map<String, SkuInfo> skuInfos = loadSkuInfos(qtyBySku.keySet());
        BigDecimal amount = ZERO;
        List<Map<String, Object>> snapshotItems = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : qtyBySku.entrySet()) {
            SkuInfo info = skuInfos.get(entry.getKey());
            if (info == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "unknown skuId: " + entry.getKey());
            }
            BigDecimal lineAmount = info.price().multiply(BigDecimal.valueOf(entry.getValue()))
                    .setScale(2, RoundingMode.HALF_UP);
            amount = amount.add(lineAmount);
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("skuId", entry.getKey());
            line.put("spuId", info.spuId());
            line.put("title", info.title());
            line.put("qty", entry.getValue());
            line.put("unitPrice", info.price().toPlainString());
            line.put("amount", lineAmount.toPlainString());
            if (info.bundleJson() != null) {
                try {
                    line.put("bundleItems", objectMapper.readTree(info.bundleJson()));
                } catch (com.fasterxml.jackson.core.JsonProcessingException invalid) {
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Invalid gift bundle");
                }
            }
            snapshotItems.add(line);
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);

        var stockOrder = new java.util.TreeMap<>(qtyBySku);
        // 原子预占库存：条件更新失败即回滚整个事务，抛 40902
        for (Map.Entry<String, Integer> entry : stockOrder.entrySet()) {
            int updated = jdbc.update(
                    "UPDATE t_inventory SET available = available - ?, locked = locked + ?, version = version + 1 "
                            + "WHERE warehouse_id = ? AND sku_id = ? AND available >= ?",
                    entry.getValue(), entry.getValue(), warehouseId, entry.getKey(), entry.getValue());
            if (updated == 0) {
                throw new BizException(ErrorCode.INSUFFICIENT_STOCK, "INSUFFICIENT_STOCK: " + entry.getKey());
            }
        }

        BigDecimal deliveryFee = DeliveryPoint.fee(amount, distanceKm);
        BigDecimal discount = ZERO;
        BigDecimal payAmount = amount.add(deliveryFee).subtract(discount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal subsidy = deliveryFee.compareTo(ZERO) == 0 ? SUBSIDY : ZERO;

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireAt = now.plusSeconds(payTimeoutSeconds);
        String orderNo = BusinessNumber.next("O").substring(0, 28);
        String snapshotId = "SNAP-" + orderNo.substring(1);
        String addressJson = addressSnapshot(request);
        String itemsJson = toJson(snapshotItems);
        String splitRatioJson = toJson(Map.of(
                "warehouse", FIXED_SPLIT_RATIO.getWarehouse(),
                "market", FIXED_SPLIT_RATIO.getMarket(),
                "hq", FIXED_SPLIT_RATIO.getHq()));

        String referrer = null;
        if (userId != null && userId.matches("[0-9]{1,18}")) {
            referrer = jdbc.query("SELECT referrer_id FROM t_referral WHERE user_id = ?",
                    (rs, n) -> rs.getString(1), Long.parseLong(userId)).stream().findFirst().orElse(null);
        }
        jdbc.update("INSERT INTO t_order (id, order_no, user_id, referrer_id, warehouse_id, status, amount, delivery_fee, "
                        + "discount, pay_amount, pay_expire_at, idempotency_key, address_json, greeting_card, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, 'PENDING_PAY', ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), orderNo, userId == null ? "UNKNOWN" : userId, referrer, warehouseId,
                amount, deliveryFee, discount, payAmount, Timestamp.valueOf(expireAt),
                idempotencyKey, addressJson, greeting, Timestamp.valueOf(now));

        for (int i = 0; i < snapshotItems.size(); i++) {
            Map<String, Object> line = snapshotItems.get(i);
            jdbc.update("INSERT INTO t_order_item (id, order_no, sku_id, spu_id, title, qty, unit_price, amount, snapshot_id) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    BusinessNumber.nextId(), orderNo, line.get("skuId"), line.get("spuId"), line.get("title"),
                    line.get("qty"), line.get("unitPrice"), line.get("amount"), snapshotId);
        }

        jdbc.update("INSERT INTO t_order_snapshot (id, snapshot_no, order_no, items_json, subsidy, split_ratio_json, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), snapshotId, orderNo, itemsJson, subsidy, splitRatioJson, Timestamp.valueOf(now));

        for (Map.Entry<String, Integer> entry : qtyBySku.entrySet()) {
            jdbc.update("INSERT INTO t_inventory_reservation (id, order_no, sku_id, qty, expire_at, status, created_at) "
                            + "VALUES (?, ?, ?, ?, ?, 'RESERVED', ?)",
                    BusinessNumber.nextId(), orderNo, entry.getKey(), entry.getValue(),
                    Timestamp.valueOf(expireAt), Timestamp.valueOf(now));
        }

        statusLogRecorder.record(orderNo, null, "PENDING_PAY", "USER", "订单创建");

        OrderData data = new OrderData(orderNo, "PENDING_PAY", amount.toPlainString(),
                deliveryFee.toPlainString(), discount.toPlainString(), payAmount.toPlainString(),
                expireAt.format(TS_FMT), snapshotId, FIXED_SPLIT_RATIO);
        return new OrderCreateOutcome(false, data);
    }

    private OrderData findByIdempotencyKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        List<OrderData> found = jdbc.query(
                "SELECT o.order_no, o.status, o.amount, o.delivery_fee, o.discount, o.pay_amount, o.pay_expire_at, "
                        + "s.snapshot_no FROM t_order o LEFT JOIN t_order_snapshot s ON s.order_no = o.order_no "
                        + "WHERE o.idempotency_key = ?",
                (rs, n) -> new OrderData(rs.getString("order_no"), rs.getString("status"),
                        money(rs.getBigDecimal("amount")), money(rs.getBigDecimal("delivery_fee")),
                        money(rs.getBigDecimal("discount")), money(rs.getBigDecimal("pay_amount")),
                        rs.getTimestamp("pay_expire_at") == null ? null
                                : rs.getTimestamp("pay_expire_at").toLocalDateTime().format(TS_FMT),
                        rs.getString("snapshot_no"), FIXED_SPLIT_RATIO),
                key);
        return found.isEmpty() ? null : found.get(0);
    }

    private Map<String, SkuInfo> loadSkuInfos(Iterable<String> skuIds) {
        List<String> ids = new ArrayList<>();
        skuIds.forEach(ids::add);
        String placeholders = String.join(",", ids.stream().map(s -> "?").toList());
        Map<String, SkuInfo> infos = new LinkedHashMap<>();
        jdbc.query("SELECT s.sku_id, s.spu_id, s.price, p.title, p.bundle_json FROM t_sku s "
                        + "LEFT JOIN t_product p ON p.spu_id = s.spu_id "
                        + "WHERE s.sku_id IN (" + placeholders + ") AND s.status = 'ON_SALE'",
                (RowCallbackHandler) rs -> infos.put(rs.getString("sku_id"),
                        new SkuInfo(rs.getString("spu_id"), rs.getString("title"), rs.getBigDecimal("price"),rs.getString("bundle_json"))),
                ids.toArray());
        return infos;
    }

    private String addressSnapshot(OrderCreateRequest request) {
        if (request.getAddress() != null && !request.getAddress().isEmpty()) {
            return toJson(request.getAddress());
        }
        return toJson(Map.of("addressId", request.getAddressId()));
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "failed to serialize snapshot");
        }
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }


    private record SkuInfo(String spuId, String title, BigDecimal price, String bundleJson) {}

    public record OrderCreateOutcome(boolean duplicate, OrderData data) {}
}
