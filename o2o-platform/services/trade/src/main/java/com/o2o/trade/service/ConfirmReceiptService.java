package com.o2o.trade.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.ConfirmReceiptResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 确认签收：仅配送中相关状态可签收，事务内置 COMPLETED 并按快照分账比例生成清分记账流水，
 * 同时排期 V2 签收 24h 后自动分账。重复签收返回成功（幂等）。
 */
@Service
public class ConfirmReceiptService {

    private static final DateTimeFormatter PERIOD_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final StatusLogRecorder statusLogRecorder;

    public ConfirmReceiptService(JdbcTemplate jdbc, ObjectMapper objectMapper, StatusLogRecorder statusLogRecorder) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Transactional
    public ConfirmReceiptResponse confirm(String orderNo) {
        UserContext.CurrentUser current = UserContext.get();
        if (current == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "login required");
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String no = orderNo.trim();
        List<OrderRow> rows = jdbc.query(
                "SELECT o.order_no, o.user_id, o.warehouse_id, o.status, o.pay_amount, s.split_ratio_json "
                        + "FROM t_order o LEFT JOIN t_order_snapshot s ON s.order_no = o.order_no "
                        + "WHERE o.order_no = ?",
                (rs, n) -> new OrderRow(rs.getString("order_no"), rs.getString("user_id"),
                        rs.getLong("warehouse_id"), rs.getString("status"),
                        rs.getBigDecimal("pay_amount"), rs.getString("split_ratio_json")),
                no);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        OrderRow order = rows.get(0);
        if (current.role() == Role.CONSUMER && !current.userId().equals(order.userId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        if ("COMPLETED".equals(order.status())) {
            Integer ledgers = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM t_settlement_ledger WHERE order_no = ?", Integer.class, no);
            if (ledgers != null && ledgers >= 3) {
                return new ConfirmReceiptResponse(no, "COMPLETED", true, ledgers);
            }
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "order already completed without settlement");
        }

        int updated = current.role() == Role.CONSUMER
                ? jdbc.update("UPDATE t_order SET status = 'COMPLETED' WHERE order_no = ? AND user_id = ? "
                        + "AND status = 'DELIVERING'", no, current.userId())
                : jdbc.update("UPDATE t_order SET status = 'COMPLETED' WHERE order_no = ? "
                        + "AND status = 'DELIVERING'", no);
        if (updated != 1) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "order is not deliverable in status: " + order.status());
        }

        settle(order, order.splitRatioJson(), current.role().name(), "确认签收并触发清分记账");
        return new ConfirmReceiptResponse(no, "COMPLETED", true, 3);
    }

    /**
     * 配送回调 SIGNED 驱动订单完成并按快照触发清分记账（与用户确认签收共用同一套清分逻辑）。
     */
    @Transactional
    public void completeFromCallback(String orderNo) {
        if (orderNo == null || orderNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String no = orderNo.trim();
        List<OrderRow> rows = jdbc.query(
                "SELECT o.order_no, o.user_id, o.warehouse_id, o.status, o.pay_amount, s.split_ratio_json "
                        + "FROM t_order o LEFT JOIN t_order_snapshot s ON s.order_no = o.order_no "
                        + "WHERE o.order_no = ?",
                (rs, n) -> new OrderRow(rs.getString("order_no"), rs.getString("user_id"),
                        rs.getLong("warehouse_id"), rs.getString("status"),
                        rs.getBigDecimal("pay_amount"), rs.getString("split_ratio_json")),
                no);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        OrderRow order = rows.get(0);
        if ("COMPLETED".equals(order.status())) {
            Integer ledgers = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM t_settlement_ledger WHERE order_no = ?", Integer.class, no);
            if (ledgers != null && ledgers >= 3) {
                return;
            }
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "order already completed without settlement");
        }
        int updated = jdbc.update(
                "UPDATE t_order SET status = 'COMPLETED' WHERE order_no = ? "
                        + "AND status = 'DELIVERING'", no);
        if (updated != 1) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "order is not completable in status: " + order.status());
        }
        settle(order, order.splitRatioJson(), "RIDER", "配送回调 SIGNED 驱动订单完成并触发清分记账");
    }

    private void settle(OrderRow order, String splitRatioJson, String operator, String remark) {
        String no = order.orderNo();
        Map<String, BigDecimal> ratios = parseRatios(splitRatioJson);
        LocalDateTime now = LocalDateTime.now();
        String period = now.format(PERIOD_FMT);
        List<Party> parties = List.of(
                new Party("WAREHOUSE", "WH-" + order.warehouseId(), ratios.get("warehouse")),
                new Party("MARKET", "MKT-001", ratios.get("market")),
                new Party("HQ", "HQ-001", ratios.get("hq")));
        BigDecimal allocated = BigDecimal.ZERO;
        for (int i = 0; i < parties.size(); i++) {
            Party p = parties.get(i);
            BigDecimal amount = i == parties.size() - 1
                    ? order.payAmount().subtract(allocated)
                    : order.payAmount().multiply(p.ratio()).setScale(2, RoundingMode.HALF_UP);
            allocated = allocated.add(amount);
            jdbc.update("INSERT INTO t_settlement_ledger (id, order_no, party_type, party_id, ratio, amount, "
                            + "status, period, created_at) VALUES (?, ?, ?, ?, ?, ?, 'LEDGERED', ?, ?)",
                    BusinessNumber.nextId(), no, p.type(), p.partyId(), p.ratio(), amount,
                    period, Timestamp.valueOf(now));
            jdbc.update("INSERT INTO t_profit_share (id, share_no, order_no, merchant_id, party_type, amount, "
                            + "trigger_at, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)",
                    BusinessNumber.nextId(), BusinessNumber.next("SH"), no,
                    "MCH-" + order.warehouseId(), p.type(), amount,
                    Timestamp.valueOf(now.plusHours(24)), Timestamp.valueOf(now));
        }
        statusLogRecorder.record(no, order.status(), "COMPLETED", operator, remark);
    }

    private Map<String, BigDecimal> parseRatios(String json) {
        if (json == null || json.isBlank()) {
            return Map.of("warehouse", new BigDecimal("0.20"),
                    "market", new BigDecimal("0.05"), "hq", new BigDecimal("0.75"));
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, BigDecimal>>() {});
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "invalid split ratio snapshot");
        }
    }

    private record OrderRow(String orderNo, String userId, long warehouseId, String status,
                            BigDecimal payAmount, String splitRatioJson) {}
    private record Party(String type, String partyId, BigDecimal ratio) {}
}
