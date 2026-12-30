package com.o2o.trade.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 退款回调事务处理：更新退款单与订单状态；SUCCESS 时按订单快照分账比例生成 V2 分账回退明细，
 * 并冲销对应清分记账与分账排期。
 */
@Service
public class RefundCallbackApplyService {

    private static final Map<String, String> RATIO_KEY = Map.of(
            "WAREHOUSE", "warehouse", "MARKET", "market", "HQ", "hq");
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final StatusLogRecorder statusLogRecorder;

    public RefundCallbackApplyService(JdbcTemplate jdbc, ObjectMapper objectMapper,
                                      StatusLogRecorder statusLogRecorder) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Transactional
    public void apply(long logId, String refundNo, String orderNo, String result,
                      BigDecimal amount, String rawJson) {
        List<RefundRow> refunds = jdbc.query(
                "SELECT order_no, amount, status FROM t_refund WHERE refund_no = ?",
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
            Integer ledgers = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM t_settlement_ledger WHERE order_no = ?", Integer.class, orderNo);
            String restored = (ledgers != null && ledgers > 0) ? "COMPLETED" : "WAIT_ACCEPT";
            jdbc.update("UPDATE t_order SET status = ? WHERE order_no = ? AND status = 'REFUNDING'",
                    restored, orderNo);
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
        jdbc.update("UPDATE t_order SET status = 'REFUNDED' WHERE order_no = ? AND status = 'REFUNDING'",
                orderNo);
        RollbackResult rollback = rollbackProfitShare(orderNo, refundNo, amount, now);
        String remark = "退款回调成功，退款单 " + refundNo + " 已原路退回"
                + (rollback.count() > 0 ? "，V2 分账回退 " + rollback.count() + " 笔（" + rollback.rollbackNo() + "）" : "");
        statusLogRecorder.record(orderNo, "REFUNDING", "REFUNDED", "SYSTEM", remark);
        if (rollback.rollbackNo() != null) {
            jdbc.update("UPDATE t_refund SET rollback_no = ? WHERE refund_no = ?", rollback.rollbackNo(), refundNo);
        }
        jdbc.update("UPDATE t_callback_log SET status = 'APPLIED', reason = 'REFUNDED', "
                        + "refund_no = ?, rollback_no = ?, raw_json = ?, updated_at = CURRENT_TIMESTAMP "
                        + "WHERE id = ?",
                refundNo, rollback.rollbackNo(), rawJson, logId);
    }

    /** 按快照比例追回已排期/已分账金额，返回首个回退单号与回退笔数 */
    private RollbackResult rollbackProfitShare(String orderNo, String refundNo, BigDecimal refundAmount,
                                               LocalDateTime now) {
        List<ShareRow> shares = jdbc.query(
                "SELECT id, share_no, party_type, amount FROM t_profit_share "
                        + "WHERE order_no = ? AND status IN ('PENDING', 'SHARED') ORDER BY id ASC",
                (rs, n) -> new ShareRow(rs.getLong("id"), rs.getString("share_no"),
                        rs.getString("party_type"), rs.getBigDecimal("amount")),
                orderNo);
        if (shares.isEmpty()) {
            return new RollbackResult(null, 0);
        }
        Map<String, BigDecimal> ratios = loadRatios(orderNo);
        BigDecimal allocated = BigDecimal.ZERO;
        String firstRollbackNo = null;
        int count = 0;
        for (int i = 0; i < shares.size(); i++) {
            ShareRow share = shares.get(i);
            BigDecimal ratio = ratios.getOrDefault(RATIO_KEY.getOrDefault(share.partyType(), ""),
                    BigDecimal.ZERO);
            BigDecimal rollbackAmount = i == shares.size() - 1
                    ? refundAmount.subtract(allocated)
                    : refundAmount.multiply(ratio).setScale(2, RoundingMode.HALF_UP);
            if (rollbackAmount.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            allocated = allocated.add(rollbackAmount);
            String rollbackNo = BusinessNumber.next("RB");
            if (firstRollbackNo == null) {
                firstRollbackNo = rollbackNo;
            }
            count++;
            jdbc.update("INSERT INTO t_profit_share_rollback (id, rollback_no, share_no, order_no, refund_no, "
                            + "party_type, amount, status, created_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, 'ROLLBACKED', ?)",
                    now.getNano() + 970_000_000_000L + share.id(), rollbackNo, share.shareNo(),
                    orderNo, refundNo, share.partyType(), rollbackAmount, Timestamp.valueOf(now));
            jdbc.update("UPDATE t_profit_share SET status = 'ROLLBACKED', rollback_no = ? WHERE id = ?",
                    rollbackNo, share.id());
            jdbc.update("UPDATE t_settlement_ledger SET status = 'ROLLBACKED' "
                            + "WHERE order_no = ? AND party_type = ? AND status = 'LEDGERED'",
                    orderNo, share.partyType());
        }
        return new RollbackResult(firstRollbackNo, count);
    }

    private Map<String, BigDecimal> loadRatios(String orderNo) {
        List<String> rows = jdbc.query(
                "SELECT split_ratio_json FROM t_order_snapshot WHERE order_no = ?",
                (rs, n) -> rs.getString("split_ratio_json"), orderNo);
        if (rows.isEmpty() || rows.get(0) == null || rows.get(0).isBlank()) {
            return Map.of("warehouse", new BigDecimal("0.20"),
                    "market", new BigDecimal("0.05"), "hq", new BigDecimal("0.75"));
        }
        try {
            return objectMapper.readValue(rows.get(0), new TypeReference<Map<String, BigDecimal>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private void markIgnored(long logId, String reason, String rawJson) {
        // 金额不一致等异常回调不占用幂等键，后续正确金额回调仍可正常处理
        jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'IGNORED', reason = ?, raw_json = ?, "
                        + "updated_at = CURRENT_TIMESTAMP WHERE id = ?", reason, rawJson, logId);
    }

    private record RefundRow(String orderNo, BigDecimal amount, String status) {}
    private record ShareRow(long id, String shareNo, String partyType, BigDecimal amount) {}
    private record RollbackResult(String rollbackNo, int count) {}
}
