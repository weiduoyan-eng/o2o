package com.o2o.trade.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.OrderDetailResponse;
import com.o2o.trade.dto.SplitRatio;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 订单详情：按订单号 + 当前用户隔离查询，聚合订单主表、明细、快照与收货地址快照。
 */
@Service
public class OrderDetailService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public OrderDetailService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public OrderDetailResponse detail(String orderNo, String userId) {
        if (userId == null || userId.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "login required");
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String no = orderNo.trim();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT o.order_no, o.user_id, o.warehouse_id, o.status, o.amount, o.delivery_fee, o.discount, "
                        + "o.pay_amount, o.referrer_id, o.pay_expire_at, o.address_json, o.greeting_card, o.cancel_reason, o.created_at, "
                        + "s.snapshot_no FROM t_order o LEFT JOIN t_order_snapshot s ON s.order_no = o.order_no "
                        + "WHERE o.order_no = ? AND o.user_id = ?",
                no, userId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        Map<String, Object> row = rows.get(0);
        List<OrderDetailResponse.DetailItem> items = jdbc.query(
                "SELECT sku_id, spu_id, title, qty, unit_price, amount FROM t_order_item "
                        + "WHERE order_no = ? ORDER BY id ASC",
                (rs, n) -> new OrderDetailResponse.DetailItem(
                        rs.getString("sku_id"), rs.getString("spu_id"), rs.getString("title"),
                        rs.getInt("qty"), money(rs.getBigDecimal("unit_price")),
                        money(rs.getBigDecimal("amount"))),
                no);
        var deliveries = jdbc.queryForList("SELECT delivery_no,eta_minutes FROM t_delivery WHERE order_no=? "
                + "ORDER BY CASE WHEN status='CANCELLED' THEN 1 ELSE 0 END,id DESC LIMIT 1",no);
        var delivery = deliveries.isEmpty() ? Map.<String,Object>of() : deliveries.get(0);
        Integer eta = delivery.get("eta_minutes") instanceof Number minutes ? minutes.intValue() : null;
        return new OrderDetailResponse(
                str(row.get("order_no")), str(row.get("status")), statusText(str(row.get("status"))),
                money(decimal(row.get("amount"))), money(decimal(row.get("delivery_fee"))),
                money(decimal(row.get("discount"))), money(decimal(row.get("pay_amount"))),
                formatTs(row.get("pay_expire_at")), str(row.get("warehouse_id")),
                str(delivery.get("delivery_no")), eta, str(row.get("snapshot_no")), str(row.get("referrer_id")), SplitRatio.FIXED,
                parseAddress(str(row.get("address_json"))),
                str(row.get("greeting_card")), str(row.get("cancel_reason")),
                items, formatTs(row.get("created_at")));
    }

    private Map<String, Object> parseAddress(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of("raw", json);
        }
    }

    private static String statusText(String status) {
        if (status == null) return "";
        return switch (status) {
            case "PENDING_PAY" -> "待支付";
            case "WAIT_ACCEPT" -> "待接单";
            case "PICKING" -> "拣货中";
            case "WAIT_PICKUP" -> "待取货";
            case "DELIVERING" -> "配送中";
            case "COMPLETED" -> "已完成";
            case "CANCELLED" -> "已取消";
            case "REFUNDING" -> "退款中";
            case "REFUNDED" -> "已退款";
            default -> status;
        };
    }

    private static String formatTs(Object value) {
        if (value instanceof java.time.LocalDateTime date) return date.format(TS_FMT);
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime().format(TS_FMT);
        }
        return value == null ? null : value.toString();
    }

    private static BigDecimal decimal(Object value) {
        return value instanceof BigDecimal bd ? bd : null;
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
