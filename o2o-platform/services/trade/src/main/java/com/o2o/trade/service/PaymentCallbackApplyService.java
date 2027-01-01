package com.o2o.trade.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 支付回调事务处理：金额与订单快照比对、状态机推进、配送单下发与审计日志。
 * 与回调日志的幂等认领分离，便于异常单独落库告警。
 */
@Service
public class PaymentCallbackApplyService {

    private static final DateTimeFormatter PAID_AT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final JdbcTemplate jdbc;
    private final StatusLogRecorder statusLogRecorder;

    private final SandboxDelivery sandbox;

    public PaymentCallbackApplyService(JdbcTemplate jdbc, StatusLogRecorder statusLogRecorder, SandboxDelivery sandbox) {
        this.sandbox=sandbox;
        this.jdbc = jdbc;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Transactional
    public void apply(long logId, String payNo, String orderNo, String result, BigDecimal amount,
                      String paidAtRaw, String rawJson) {
        RowMapper<PaymentRow> paymentMapper = (rs, n) -> new PaymentRow(
                rs.getString("order_no"), rs.getBigDecimal("amount"), rs.getString("status"));
        List<PaymentRow> payments = jdbc.query(
                "SELECT order_no, amount, status FROM t_payment WHERE pay_no = ?", paymentMapper, payNo);
        if (payments.isEmpty() || !orderNo.equals(payments.get(0).orderNo())) {
            markIgnored(logId, "PAYMENT_NOT_FOUND", rawJson);
            return;
        }
        PaymentRow payment = payments.get(0);

        RowMapper<OrderRow> orderMapper = (rs, n) -> new OrderRow(
                rs.getString("status"), rs.getBigDecimal("pay_amount"), rs.getTimestamp("pay_expire_at"));
        List<OrderRow> orders = jdbc.query(
                "SELECT status, pay_amount, pay_expire_at FROM t_order WHERE order_no = ?", orderMapper, orderNo);
        if (orders.isEmpty()) {
            markIgnored(logId, "ORDER_NOT_FOUND", rawJson);
            return;
        }
        OrderRow order = orders.get(0);
        if (amount.compareTo(payment.amount()) != 0 || amount.compareTo(order.payAmount()) != 0) {
            markIgnored(logId, "AMOUNT_MISMATCH", rawJson);
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime paidAt = parsePaidAt(paidAtRaw, now);
        if ("FAIL".equals(result)) {
            jdbc.update("UPDATE t_payment SET status = 'FAILED', callback_raw = ?, updated_at = ? "
                            + "WHERE pay_no = ? AND status = 'INIT'",
                    rawJson, Timestamp.valueOf(now), payNo);
            jdbc.update("UPDATE t_callback_log SET status = 'APPLIED', reason = 'PAY_FAILED', "
                            + "raw_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", rawJson, logId);
            return;
        }

        if (order.payExpireAt() != null && !order.payExpireAt().toLocalDateTime().isAfter(now)) {
            markIgnored(logId, "PAY_EXPIRED", rawJson);
            return;
        }
        int updated = jdbc.update(
                "UPDATE t_order SET status = 'WAIT_ACCEPT', paid_at = ? WHERE order_no = ? AND status = 'PENDING_PAY' AND pay_expire_at > CURRENT_TIMESTAMP",
                Timestamp.valueOf(paidAt), orderNo);
        if (updated != 1) {
            markIgnored(logId, "ORDER_STATE_NOT_PENDING_PAY", rawJson);
            return;
        }
        jdbc.update("UPDATE t_payment SET status = 'SUCCESS', callback_raw = ?, paid_at = ?, updated_at = ? "
                        + "WHERE pay_no = ?",
                rawJson, Timestamp.valueOf(paidAt), Timestamp.valueOf(now), payNo);

        // available was deducted when the order was created. Finalize only the locked units.
        record Reservation(long warehouse, String sku, int qty) {}
        var reservations = jdbc.query("SELECT o.warehouse_id, r.sku_id, r.qty FROM t_inventory_reservation r "
                        + "JOIN t_order o ON o.order_no=r.order_no WHERE r.order_no=? AND r.status='RESERVED' "
                        + "ORDER BY r.sku_id FOR UPDATE",
                (rs, n) -> new Reservation(rs.getLong(1), rs.getString(2), rs.getInt(3)), orderNo);
        for (var r : reservations) {
            if (jdbc.update("UPDATE t_inventory SET locked=locked-?, version=version+1 "
                            + "WHERE warehouse_id=? AND sku_id=? AND locked>=?",
                    r.qty(), r.warehouse(), r.sku(), r.qty()) != 1) {
                throw new IllegalStateException("Missing locked stock");
            }
        }
        jdbc.update("UPDATE t_inventory_reservation SET status='CONFIRMED' WHERE order_no=? AND status='RESERVED'", orderNo);

        String deliveryNo = null;
        String provider = "PAOTUI-A";
        int attempts = 1;
        if (sandbox.enabled()) {
            try {
                var dispatched=sandbox.dispatch(orderNo,null);
                deliveryNo=dispatched.no();
                provider=dispatched.provider();
                attempts=dispatched.attempts();
            } catch (com.o2o.common.BizException unavailable) {
                // Payment has already succeeded. HQ can safely retry dispatch on this order.
            }
        } else {
            deliveryNo=BusinessNumber.next("D");
        }
        if (deliveryNo != null) {
            jdbc.update("INSERT INTO t_delivery (id,delivery_no,order_no,provider,status,attempts,fee,eta_minutes,eta_at,created_at) "
                            + "VALUES (?,?,?,?,'WAIT_ACCEPT',?,5.00,28,?,?)",
                    BusinessNumber.nextId(),deliveryNo,orderNo,provider,attempts,
                    Timestamp.valueOf(now.plusMinutes(28)),Timestamp.valueOf(now));
        }
        statusLogRecorder.record(orderNo,"PENDING_PAY","WAIT_ACCEPT","SYSTEM",
                deliveryNo==null ? "支付成功，配送待补发" : "支付成功，配送单 "+deliveryNo+" 已下发");
        jdbc.update("UPDATE t_callback_log SET status = 'APPLIED', reason = 'ORDER_WAIT_ACCEPT', "
                        + "delivery_no = ?, raw_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                deliveryNo, rawJson, logId);
    }

    private void markIgnored(long logId, String reason, String rawJson) {
        // 金额不一致为异常回调，不占用幂等键，后续正确金额回调仍可正常处理
        jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'IGNORED', reason = ?, raw_json = ?, "
                        + "updated_at = CURRENT_TIMESTAMP WHERE id = ?", reason, rawJson, logId);
    }

    private static LocalDateTime parsePaidAt(String raw, LocalDateTime fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return LocalDateTime.parse(raw.trim(), PAID_AT_FMT);
        } catch (DateTimeParseException e) {
            return fallback;
        }
    }

    private record PaymentRow(String orderNo, BigDecimal amount, String status) {}
    private record OrderRow(String status, BigDecimal payAmount, Timestamp payExpireAt) {}
}
