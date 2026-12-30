package com.o2o.trade.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 退款回调事务处理：更新退款单与订单状态；SUCCESS 时按订单快照分账比例生成 V2 分账回退明细，
 * 并冲销对应清分记账与分账排期。
 */
@Service
public class RefundCallbackApplyService {

    private final SettlementBook book;
    private final JdbcTemplate jdbc;
    private final StatusLogRecorder statusLogRecorder;

    public RefundCallbackApplyService(JdbcTemplate jdbc, SettlementBook book,
                                      StatusLogRecorder statusLogRecorder) {
        this.jdbc = jdbc;
        this.book = book;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Transactional
    public void apply(long logId, String refundNo, String orderNo, String result,
                      BigDecimal amount, String rawJson) {
        List<RefundRow> refunds = jdbc.query(
                "SELECT order_no, amount, status FROM t_refund WHERE refund_no = ? FOR UPDATE",
                (rs, n) -> new RefundRow(rs.getString("order_no"), rs.getBigDecimal("amount"),
                        rs.getString("status")),
                refundNo);
        if (refunds.isEmpty() || !orderNo.equals(refunds.get(0).orderNo())) {
            markIgnored(logId, "REFUND_NOT_FOUND", rawJson);
            return;
        }
        RefundRow refund = refunds.get(0);
        if (amount.compareTo(refund.amount()) != 0) {
            markIgnored(logId, "AMOUNT_MISMATCH", rawJson);
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        if ("FAIL".equals(result)) {
            int updated = jdbc.update("UPDATE t_refund SET status = 'REFUND_FAILED', callback_raw = ?, "
                            + "updated_at = ? WHERE refund_no = ? AND status IN ('ARBITRATING', 'REFUNDING')",
                    rawJson, Timestamp.valueOf(now), refundNo);
            if (updated != 1) {
                markIgnored(logId, "REFUND_STATE_NOT_APPLICABLE", rawJson);
                return;
            }
            var previous = jdbc.query("SELECT from_status FROM t_order_status_log WHERE order_no=? "
                            + "AND to_status='REFUNDING' ORDER BY id DESC LIMIT 1",
                    (rs,n) -> rs.getString(1),orderNo);
            if (previous.isEmpty()) throw new IllegalStateException("Missing pre-refund status");
            String restored = previous.get(0);
            if (jdbc.update("UPDATE t_order SET status=? WHERE order_no=? AND status='REFUNDING'",restored,orderNo)!=1)
                throw new IllegalStateException("Order not refunding");
            statusLogRecorder.record(orderNo, "REFUNDING", restored, "SYSTEM",
                    "退款失败回调，订单恢复 " + restored);
            jdbc.update("UPDATE t_callback_log SET status = 'APPLIED', reason = 'REFUND_FAILED', "
                            + "refund_no = ?, raw_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    refundNo, rawJson, logId);
            return;
        }

        int updated = jdbc.update("UPDATE t_refund SET status = 'REFUNDED', refunded_at = ?, callback_raw = ?, "
                        + "updated_at = ? WHERE refund_no = ? AND status IN ('ARBITRATING', 'REFUNDING')",
                Timestamp.valueOf(now), rawJson, Timestamp.valueOf(now), refundNo);
        if (updated != 1) {
            markIgnored(logId, "REFUND_STATE_NOT_APPLICABLE", rawJson);
            return;
        }
        if (jdbc.update("UPDATE t_order SET status='REFUNDED' WHERE order_no=? AND status='REFUNDING'",orderNo)!=1)
            throw new IllegalStateException("Order not refunding");
        String rollback = book.reverse(orderNo,refundNo);
        statusLogRecorder.record(orderNo, "REFUNDING", "REFUNDED", "SYSTEM",
                "退款成功 " + refundNo + (rollback==null ? "" : " 清分冲正 " + rollback));
        jdbc.update("UPDATE t_callback_log SET status = 'APPLIED', reason = 'REFUNDED', "
                        + "refund_no = ?, rollback_no = ?, raw_json = ?, updated_at = CURRENT_TIMESTAMP "
                        + "WHERE id = ?",
                refundNo, rollback, rawJson, logId);
    }

    private void markIgnored(long logId, String reason, String rawJson) {
        // 金额不一致等异常回调不占用幂等键，后续正确金额回调仍可正常处理
        jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'IGNORED', reason = ?, raw_json = ?, "
                        + "updated_at = CURRENT_TIMESTAMP WHERE id = ?", reason, rawJson, logId);
    }

    private record RefundRow(String orderNo, BigDecimal amount, String status) {}
}
