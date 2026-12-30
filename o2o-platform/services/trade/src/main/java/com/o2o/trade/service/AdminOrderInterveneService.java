package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.AdminOrderInterveneRequest;
import com.o2o.trade.dto.AdminOrderInterveneResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 异常订单人工干预：FORCE_CANCEL / REFUND / RESCHEDULE。
 * 严格状态守卫、仓角色归属校验、库存预占释放、状态日志与后台操作审计同事务落库。
 */
@Service
public class AdminOrderInterveneService {

    private static final Set<String> ACTIONS = Set.of("FORCE_CANCEL", "REFUND", "RESCHEDULE");
    private static final Set<String> FORCE_CANCEL_ALLOWED = Set.of(
            "PENDING_PAY", "WAIT_ACCEPT", "PICKING", "WAIT_PICKUP");
    private static final Set<String> REFUND_ALLOWED = Set.of(
            "WAIT_ACCEPT", "PICKING", "WAIT_PICKUP", "DELIVERING", "COMPLETED");
    private static final Set<String> RESCHEDULE_ALLOWED = Set.of(
            "PICKING", "WAIT_PICKUP", "DELIVERING");
    private static final Set<String> DELIVERY_ACTIVE_STATUS = Set.of(
            "CREATED", "WAIT_ACCEPT", "ACCEPTED", "PICKING", "WAIT_PICKUP", "DELIVERING");
    private static final List<String> PROVIDER_CHAIN = List.of("PAOTUI-A", "PAOTUI-B");

    private final JdbcTemplate jdbc;
    private final StatusLogRecorder statusLogRecorder;

    public AdminOrderInterveneService(JdbcTemplate jdbc, StatusLogRecorder statusLogRecorder) {
        this.jdbc = jdbc;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Transactional
    public AdminOrderInterveneResponse intervene(String orderNo, AdminOrderInterveneRequest request) {
        UserContext.CurrentUser current = UserContext.get();
        if (current == null || current.userId() == null || current.userId().isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "login required");
        }
        if (current.role() != Role.HQ && current.role() != Role.WAREHOUSE) {
            throw new BizException(ErrorCode.FORBIDDEN, "Role not allowed");
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String no = orderNo.trim();
        String action = request == null || request.getAction() == null ? ""
                : request.getAction().trim().toUpperCase(Locale.ROOT);
        String reason = request == null || request.getReason() == null ? ""
                : request.getReason().trim();
        if (!ACTIONS.contains(action)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER,
                    "action must be one of FORCE_CANCEL / REFUND / RESCHEDULE");
        }
        if (reason.isEmpty() || reason.length() > 500) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "reason is required (<=500 chars)");
        }

        List<OrderRow> orders = jdbc.query(
                "SELECT user_id, warehouse_id, status, pay_amount FROM t_order WHERE order_no = ?",
                (rs, n) -> new OrderRow(rs.getString("user_id"), rs.getLong("warehouse_id"),
                        rs.getString("status"), rs.getBigDecimal("pay_amount")), no);
        if (orders.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        OrderRow order = orders.get(0);
        String beforeStatus = order.status();
        String operator = current.role() + ":" + current.userId();

        if (current.role() == Role.WAREHOUSE) {
            List<Long> owned = jdbc.query(
                    "SELECT id FROM t_warehouse WHERE owner_id = ? AND deleted = 0",
                    (rs, n) -> rs.getLong("id"), current.userId());
            if (!owned.contains(order.warehouseId())) {
                throw new BizException(ErrorCode.FORBIDDEN, "order does not belong to current warehouse user");
            }
        }

        String afterStatus = beforeStatus;
        String refundNo = null;
        String deliveryNo = null;
        String provider = null;
        boolean releasedStock = false;
        String remark;

        switch (action) {
            case "FORCE_CANCEL" -> {
                if (!FORCE_CANCEL_ALLOWED.contains(beforeStatus)) {
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                            "FORCE_CANCEL not allowed in status: " + beforeStatus);
                }
                afterStatus = "CANCELLED";
                int updated = jdbc.update(
                        "UPDATE t_order SET status = 'CANCELLED', cancel_reason = ? "
                                + "WHERE order_no = ? AND status IN ('PENDING_PAY','WAIT_ACCEPT','PICKING','WAIT_PICKUP')",
                        "[ADMIN:" + operator + "] " + reason, no);
                if (updated != 1) {
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "order status changed concurrently");
                }
                releasedStock = releaseReservations(no);
                jdbc.update("UPDATE t_payment SET status = 'CLOSED', updated_at = ? "
                        + "WHERE order_no = ? AND status = 'INIT'", Timestamp.valueOf(LocalDateTime.now()), no);
                jdbc.update("UPDATE t_delivery SET status = 'CANCELLED', updated_at = ? "
                        + "WHERE order_no = ? AND status IN " + deliveryActiveSql(),
                        Timestamp.valueOf(LocalDateTime.now()), no);
                statusLogRecorder.record(no, beforeStatus, afterStatus, operator, "后台强制取消: " + reason);
                remark = "已强制取消订单" + (releasedStock ? "并释放库存预占" : "");
            }
            case "REFUND" -> {
                if (!REFUND_ALLOWED.contains(beforeStatus)) {
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                            "REFUND not allowed in status: " + beforeStatus);
                }
                afterStatus = "REFUNDING";
                int updated = jdbc.update(
                        "UPDATE t_order SET status = 'REFUNDING' WHERE order_no = ? AND status IN ("
                                + "?, ?, ?, ?, ?)",
                        no, "WAIT_ACCEPT", "PICKING", "WAIT_PICKUP", "DELIVERING", "COMPLETED");
                if (updated != 1) {
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "order status changed concurrently");
                }
                LocalDateTime now = LocalDateTime.now();
                refundNo = BusinessNumber.next("R");
                jdbc.update("INSERT INTO t_refund (id, refund_no, order_no, user_id, amount, reason, "
                                + "status, created_at) VALUES (?, ?, ?, ?, ?, ?, 'ARBITRATING', ?)",
                        BusinessNumber.nextId(), refundNo, no, order.userId(), order.payAmount(),
                        "[ADMIN:" + operator + "] " + reason, Timestamp.valueOf(now));
                statusLogRecorder.record(no, beforeStatus, afterStatus, operator, "后台发起退款: " + reason);
                remark = "已发起全额退款仲裁 " + refundNo;
            }
            case "RESCHEDULE" -> {
                if (!RESCHEDULE_ALLOWED.contains(beforeStatus)) {
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                            "RESCHEDULE not allowed in status: " + beforeStatus);
                }
                List<DeliveryRow> deliveries = jdbc.query(
                        "SELECT delivery_no, provider, status, attempts FROM t_delivery WHERE order_no = ? "
                                + "ORDER BY id DESC LIMIT 1",
                        (rs, n) -> new DeliveryRow(rs.getString("delivery_no"), rs.getString("provider"),
                                rs.getString("status"), rs.getInt("attempts")), no);
                LocalDateTime now = LocalDateTime.now();
                if (!deliveries.isEmpty() && DELIVERY_ACTIVE_STATUS.contains(deliveries.get(0).status())) {
                    DeliveryRow delivery = deliveries.get(0);
                    deliveryNo = delivery.deliveryNo();
                    int idx = PROVIDER_CHAIN.indexOf(delivery.provider());
                    provider = idx >= 0 && idx + 1 < PROVIDER_CHAIN.size()
                            ? PROVIDER_CHAIN.get(idx + 1) : PROVIDER_CHAIN.get(0);
                    int nextAttempt = delivery.attempts() + 1;
                    int updated = jdbc.update(
                            "UPDATE t_delivery SET provider = ?, attempts = ?, updated_at = ? "
                                    + "WHERE delivery_no = ? AND status IN " + deliveryActiveSql(),
                            provider, nextAttempt, Timestamp.valueOf(now), deliveryNo);
                    if (updated != 1) {
                        throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "delivery status changed concurrently");
                    }
                    jdbc.update("INSERT INTO t_delivery_attempt "
                                    + "(id, order_no, provider, attempt_no, status, reason, created_at) "
                                    + "VALUES (?, ?, ?, ?, 'SUCCESS', ?, ?)",
                            BusinessNumber.nextId(), no, provider, nextAttempt,
                            "ADMIN_RESCHEDULE:" + delivery.provider() + "->" + provider, Timestamp.valueOf(now));
                    jdbc.update("INSERT INTO t_delivery_escalation_log "
                                    + "(id, delivery_no, order_no, action, reason, provider_before, provider_after, "
                                    + "tip_amount, call_result, idempotency_key, remark, created_at) "
                                    + "VALUES (?, ?, ?, 'SWITCH_PROVIDER', 'ADMIN_RESCHEDULE', ?, ?, 0.00, NULL, NULL, ?, ?)",
                            BusinessNumber.nextId(), deliveryNo, no, delivery.provider(), provider,
                            reason, Timestamp.valueOf(now));
                    remark = "已重新调度配送 " + deliveryNo + "（" + delivery.provider() + " → " + provider + "）";
                } else {
                    deliveryNo = BusinessNumber.next("D");
                    provider = PROVIDER_CHAIN.get(0);
                    jdbc.update("INSERT INTO t_delivery (id, delivery_no, order_no, provider, status, "
                                    + "attempts, fee, tip_amount, created_at, updated_at) "
                                    + "VALUES (?, ?, ?, ?, 'CREATED', 1, 0.00, 0.00, ?, ?)",
                            BusinessNumber.nextId(), deliveryNo, no, provider,
                            Timestamp.valueOf(now), Timestamp.valueOf(now));
                    jdbc.update("INSERT INTO t_delivery_attempt "
                                    + "(id, order_no, provider, attempt_no, status, reason, created_at) "
                                    + "VALUES (?, ?, ?, 1, 'CREATED', 'ADMIN_RESCHEDULE', ?)",
                            BusinessNumber.nextId(), no, provider, Timestamp.valueOf(now));
                    remark = "已重新发起配送调度 " + deliveryNo + "（" + provider + "）";
                }
            }
            default -> throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid action: " + action);
        }

        int processedReviews = jdbc.update(
                "UPDATE t_manual_review_queue SET status = 'PROCESSED', processed_at = ? "
                        + "WHERE order_no = ? AND status = 'PENDING'",
                Timestamp.valueOf(LocalDateTime.now()), no);
        jdbc.update("INSERT INTO t_op_log (id, order_no, from_status, to_status, operator, operator_role, "
                        + "action, remark, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), no, beforeStatus, afterStatus, operator, current.role().name(),
                action, "[后台干预] " + reason, Timestamp.valueOf(LocalDateTime.now()));

        return new AdminOrderInterveneResponse(no, action, beforeStatus, afterStatus, true,
                remark, refundNo, deliveryNo, provider, releasedStock, processedReviews);
    }

    private boolean releaseReservations(String orderNo) {
        Long warehouseId = jdbc.queryForObject(
                "SELECT warehouse_id FROM t_order WHERE order_no = ?", Long.class, orderNo);
        List<Reservation> reservations = jdbc.query(
                "SELECT sku_id, qty FROM t_inventory_reservation WHERE order_no = ? AND status = 'RESERVED'",
                (rs, n) -> new Reservation(rs.getString("sku_id"), rs.getInt("qty")), orderNo);
        for (Reservation r : reservations) {
            int released = jdbc.update(
                    "UPDATE t_inventory SET available = available + ?, locked = locked - ?, version = version + 1 "
                            + "WHERE warehouse_id = ? AND sku_id = ? AND locked >= ?",
                    r.qty(), r.qty(), warehouseId, r.skuId(), r.qty());
            if (released != 1) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "failed to release inventory reservation");
            }
        }
        jdbc.update("UPDATE t_inventory_reservation SET status = 'RELEASED' "
                + "WHERE order_no = ? AND status = 'RESERVED'", orderNo);
        return !reservations.isEmpty();
    }

    private static String deliveryActiveSql() {
        return "('CREATED','WAIT_ACCEPT','ACCEPTED','PICKING','WAIT_PICKUP','DELIVERING')";
    }

    private record OrderRow(String userId, long warehouseId, String status, BigDecimal payAmount) {}
    private record Reservation(String skuId, int qty) {}
    private record DeliveryRow(String deliveryNo, String provider, String status, int attempts) {}
}
