package com.o2o.trade.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.trade.dto.ProfitShareReceiver;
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
 * V2 分账 / 回退结果回调事务处理：
 * - SUCCESS：确认分账单与清分流水（或回退明细）状态，写回调回执；
 * - FAIL / 金额不一致 / 业务单不存在：落告警与人工处理队列（t_manual_review_queue + t_alert_message）。
 */
@Service
public class ProfitShareCallbackApplyService {

    private static final List<String> SECONDARY_PARTIES = List.of("WAREHOUSE", "MARKET");

    private final JdbcTemplate jdbc;
    private final MerchantShareChannel channel;
    private final ObjectMapper objectMapper;

    public ProfitShareCallbackApplyService(JdbcTemplate jdbc, ObjectMapper objectMapper, MerchantShareChannel channel) {
        this.channel=channel;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void apply(long logId, String shareNo, String orderNo, String result,
                      String receiversDigest, String rawJson) {
        boolean rollback = isRollbackCallback(shareNo);
        if (rollback) {
            applyRollback(logId, shareNo, orderNo, result, receiversDigest, rawJson);
        } else {
            applyShare(logId, shareNo, orderNo, result, receiversDigest, rawJson);
        }
    }

    private void applyShare(long logId, String shareNo, String orderNo, String result,
                            String receiversDigest, String rawJson) {
        ExecutionRow exec = findExecution(shareNo, orderNo);
        if (exec == null && (shareNo == null || !shareNo.startsWith("SH"))) {
            reject(logId,shareNo,orderNo,"SHARE_NOT_FOUND",rawJson,false);
            return;
        }
        String resolvedOrder = orderNo == null || orderNo.isEmpty()
                ? (exec == null ? null : exec.orderNo()) : orderNo;
        if (exec != null && resolvedOrder != null && !resolvedOrder.equals(exec.orderNo())) {
            reject(logId, shareNo, resolvedOrder, "ORDER_MISMATCH", rawJson, true);
            return;
        }
        if (exec!=null && "FAIL".equals(result)) {
            Integer confirmed=jdbc.queryForObject("SELECT COUNT(*) FROM t_callback_log WHERE callback_type='PROFIT_SHARE' "
                    + "AND share_no=? AND result='SUCCESS' AND status='APPLIED'",Integer.class,exec.shareNo());
            if (confirmed!=null && confirmed>0) {
                reject(logId,shareNo,resolvedOrder,"SHARE_ALREADY_CONFIRMED",rawJson,false);
                return;
            }
        }
        List<ShareRow> active = loadActiveShares(shareNo, resolvedOrder);
        if (exec!=null) active=active.stream().filter(row -> SECONDARY_PARTIES.contains(row.partyType())).toList();
        if (active.isEmpty()) {
            reject(logId, shareNo, resolvedOrder, "SHARE_NOT_FOUND", rawJson, true);
            return;
        }
        String actualOrder = resolvedOrder == null ? active.get(0).orderNo() : resolvedOrder;
        if (active.stream().anyMatch(row -> !actualOrder.equals(row.orderNo()))) {
            reject(logId,shareNo,actualOrder,"ORDER_MISMATCH",rawJson,false);
            return;
        }

        if (channel.enabled() && exec!=null && "SUCCESS".equals(result) && receiversDigest.isEmpty()) {
            reject(logId,shareNo,actualOrder,"AMOUNT_MISMATCH",rawJson,false);
            return;
        }
        if (!receiversDigest.isEmpty()) {
            BigDecimal expected = expectedReceiversAmount(exec, active);
            BigDecimal provided = sumReceivers(receiversDigest);
            if (provided == null || expected.compareTo(provided) != 0 || !matchesExecution(exec,receiversDigest)) {
                reject(logId, shareNo, actualOrder, "AMOUNT_MISMATCH", rawJson, false);
                return;
            }
        }

        LocalDateTime now = LocalDateTime.now();
        Timestamp ts = Timestamp.valueOf(now);
        String status = "SUCCESS".equals(result) ? "SHARED" : "FAILED";
        String callbackStatus = "SUCCESS".equals(result) ? "SUCCESS" : "FAIL";

        for (ShareRow share : active) {
            jdbc.update("UPDATE t_profit_share SET status = ?, callback_status = ?, callback_at = ?, "
                            + "callback_raw = ? WHERE id = ?",
                    status, callbackStatus, ts, rawJson, share.id());
        }
        if (exec != null) {
            jdbc.update("UPDATE t_profit_share_execution SET status = ? WHERE id = ?",
                    "SUCCESS".equals(result) ? "SUCCESS" : "FAILED", exec.id());
        }

        String reason;
        if ("SUCCESS".equals(result)) {
            reason = "PROFIT_SHARE_SUCCESS";
        } else {
            reason = "MANUAL_REVIEW_QUEUED";
            enqueue(actualOrder, shareNo == null || shareNo.isEmpty() ? execShareNo(exec) : shareNo,
                    "PROFIT_SHARE_FAIL", "SHARE",
                    "V2 分账结果回调 FAIL：" + (shareNo == null || shareNo.isEmpty() ? execShareNo(exec) : shareNo)
                            + "，订单 " + actualOrder + " 的分账单与清分流水已置 FAILED，需人工核查并重试");
        }
        jdbc.update("UPDATE t_callback_log SET status = 'APPLIED', reason = ?, order_no = ?, share_no = ?, "
                        + "raw_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                reason, actualOrder, shareNo == null ? execShareNo(exec) : shareNo, rawJson, logId);
    }

    private void applyRollback(long logId, String shareNo, String orderNo, String result,
                               String receiversDigest, String rawJson) {
        List<RollbackRow> rows = loadRollbacks(shareNo, orderNo);
        if (rows.isEmpty()) {
            reject(logId, shareNo, orderNo, "ROLLBACK_NOT_FOUND", rawJson, true);
            return;
        }
        String actualOrder = orderNo == null || orderNo.isEmpty() ? rows.get(0).orderNo() : orderNo;
        if (!receiversDigest.isEmpty()) {
            BigDecimal expected = rows.stream().map(RollbackRow::amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal provided = sumReceivers(receiversDigest);
            if (provided == null || expected.compareTo(provided) != 0) {
                reject(logId, shareNo, actualOrder, "AMOUNT_MISMATCH", rawJson, false);
                return;
            }
        }

        LocalDateTime now = LocalDateTime.now();
        Timestamp ts = Timestamp.valueOf(now);
        String status = "SUCCESS".equals(result) ? "ROLLBACKED" : "FAILED";
        String callbackStatus = "SUCCESS".equals(result) ? "SUCCESS" : "FAIL";
        for (RollbackRow row : rows) {
            jdbc.update("UPDATE t_profit_share_rollback SET status = ? WHERE id = ?", status, row.id());
            jdbc.update("UPDATE t_profit_share SET callback_status = ?, callback_at = ?, callback_raw = ? "
                            + "WHERE share_no = ?", callbackStatus, ts, rawJson, row.shareNo());
        }
        String reason;
        if ("SUCCESS".equals(result)) {
            reason = "PROFIT_SHARE_ROLLBACK_SUCCESS";
        } else {
            reason = "ROLLBACK_FAIL_MANUAL_REVIEW";
            enqueue(actualOrder, shareNo, "PROFIT_SHARE_ROLLBACK_FAIL", "ROLLBACK",
                    "V2 分账回退结果回调 FAIL：" + shareNo + "，订单 " + actualOrder
                            + " 的回退明细已置 FAILED，需人工介入追回资金");
        }
        jdbc.update("UPDATE t_callback_log SET status = 'APPLIED', reason = ?, rollback_no = ?, "
                        + "order_no = ?, share_no = ?, raw_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                reason, shareNo, actualOrder, shareNo, rawJson, logId);
    }

    /** 异常回调：释放幂等键便于重试，按异常类型决定是否入人工队列 */
    private void reject(long logId, String shareNo, String orderNo, String reason,
                        String rawJson, boolean enqueue) {
        jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'IGNORED', reason = ?, "
                        + "order_no = ?, share_no = ?, raw_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                reason, orderNo, shareNo, rawJson, logId);
        if (enqueue) {
            enqueue(orderNo, shareNo, "PROFIT_SHARE_" + reason, "SHARE",
                    "V2 分账回调异常 " + reason + "：shareNo=" + shareNo + "，orderNo=" + orderNo
                            + "，需人工核查后触发重试");
        }
    }

    private void enqueue(String orderNo, String bizNo, String alertType, String bizType, String reason) {
        LocalDateTime now = LocalDateTime.now();
        String queueNo = BusinessNumber.next("MR-");
        long id = BusinessNumber.nextId();
        jdbc.update("INSERT INTO t_manual_review_queue (id, queue_no, alert_type, biz_type, biz_no, order_no, "
                        + "reason, status, raw_json, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)",
                id, queueNo, alertType, bizType, bizNo, orderNo, reason, "{}", Timestamp.valueOf(now));
        jdbc.update("INSERT INTO t_alert_message (id, channel, alert_type, title, content, biz_no, order_no, "
                        + "status, created_at) VALUES (?, 'IN_APP', ?, ?, ?, ?, ?, 'UNREAD', ?)",
                id + 1, alertType, "V2 分账回调告警 · " + alertType, reason, bizNo, orderNo,
                Timestamp.valueOf(now));
    }

    private boolean isRollbackCallback(String shareNo) {
        if (shareNo == null || !shareNo.toUpperCase().startsWith("RB")) {
            return false;
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_profit_share_rollback WHERE rollback_no = ?", Integer.class, shareNo);
        return count != null && count > 0;
    }

    private ExecutionRow findExecution(String shareNo, String orderNo) {
        String sql = "SELECT id, order_no, share_no, status, receivers_json FROM t_profit_share_execution ";
        List<ExecutionRow> rows;
        if (shareNo != null && !shareNo.isEmpty()) {
            rows = jdbc.query(sql + "WHERE share_no = ? FOR UPDATE",
                    (rs, n) -> new ExecutionRow(rs.getLong("id"), rs.getString("order_no"),
                            rs.getString("share_no"), rs.getString("status"), rs.getString("receivers_json")),
                    shareNo);
        } else if (orderNo != null && !orderNo.isEmpty()) {
            rows = jdbc.query(sql + "WHERE order_no = ? ORDER BY id DESC LIMIT 1 FOR UPDATE",
                    (rs, n) -> new ExecutionRow(rs.getLong("id"), rs.getString("order_no"),
                            rs.getString("share_no"), rs.getString("status"), rs.getString("receivers_json")),
                    orderNo);
        } else {
            rows = List.of();
        }
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 包含 FAILED 行：回调 FAIL 后人工重试成功仍可再次确认/恢复状态 */
    private List<ShareRow> loadActiveShares(String shareNo, String orderNo) {
        String sql = "SELECT id, share_no, order_no, party_type, amount FROM t_profit_share "
                + "WHERE status IN ('PENDING', 'SHARED', 'FAILED') ";
        if (shareNo != null && shareNo.toUpperCase().startsWith("SH")) {
            return jdbc.query(sql + "AND share_no = ?",
                    (rs, n) -> new ShareRow(rs.getLong("id"), rs.getString("share_no"),
                            rs.getString("order_no"), rs.getString("party_type"), rs.getBigDecimal("amount")),
                    shareNo);
        }
        if (orderNo == null || orderNo.isEmpty()) {
            return List.of();
        }
        return jdbc.query(sql + "AND order_no = ? ORDER BY id ASC",
                (rs, n) -> new ShareRow(rs.getLong("id"), rs.getString("share_no"),
                        rs.getString("order_no"), rs.getString("party_type"), rs.getBigDecimal("amount")),
                orderNo);
    }

    private List<RollbackRow> loadRollbacks(String shareNo, String orderNo) {
        String sql = "SELECT id, rollback_no, share_no, order_no, amount FROM t_profit_share_rollback ";
        if (shareNo != null && !shareNo.isEmpty()) {
            return jdbc.query(sql + "WHERE rollback_no = ?",
                    (rs, n) -> new RollbackRow(rs.getLong("id"), rs.getString("rollback_no"),
                            rs.getString("share_no"), rs.getString("order_no"), rs.getBigDecimal("amount")),
                    shareNo);
        }
        if (orderNo == null || orderNo.isEmpty()) {
            return List.of();
        }
        return jdbc.query(sql + "WHERE order_no = ? ORDER BY id DESC",
                (rs, n) -> new RollbackRow(rs.getLong("id"), rs.getString("rollback_no"),
                        rs.getString("share_no"), rs.getString("order_no"), rs.getBigDecimal("amount")),
                orderNo);
    }

    /** 预期金额优先取执行单 receivers 快照（二级商户），否则取激活分账行的二级商户金额 */
    private BigDecimal expectedReceiversAmount(ExecutionRow exec, List<ShareRow> active) {
        if (exec != null && exec.receiversJson() != null && !exec.receiversJson().isBlank()) {
            try {
                List<ProfitShareReceiver> list = objectMapper.readValue(exec.receiversJson(),
                        new TypeReference<List<ProfitShareReceiver>>() {});
                BigDecimal sum = BigDecimal.ZERO;
                for (ProfitShareReceiver r : list) {
                    if (r != null && r.getAmount() != null) {
                        sum = sum.add(new BigDecimal(r.getAmount().trim()));
                    }
                }
                if (sum.compareTo(BigDecimal.ZERO) > 0) {
                    return sum.setScale(2, RoundingMode.HALF_UP);
                }
            } catch (Exception ignored) {
                // 回退到分账行金额
            }
        }
        return active.stream()
                .filter(s -> SECONDARY_PARTIES.contains(s.partyType()))
                .map(ShareRow::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private boolean matchesExecution(ExecutionRow execution, String digest) {
        if (execution == null) return true;
        try {
            var items = objectMapper.readValue(execution.receiversJson(),new TypeReference<List<ProfitShareReceiver>>() {});
            var expected = new java.util.ArrayList<String>();
            for (var receiver : items)
                expected.add(receiver.getPartyType()+"|"+receiver.getMerchantId()+"|"+receiver.getAmount());
            for (String entry : digest.split(",",-1)) if (!expected.remove(entry)) return false;
            return expected.isEmpty();
        } catch (Exception malformed) {
            return false;
        }
    }

    private BigDecimal sumReceivers(String digest) {
        BigDecimal sum = BigDecimal.ZERO;
        String[] parts = digest.split(",");
        for (String part : parts) {
            String[] fields = part.split("\\|", -1);
            if (fields.length < 3 || fields[2].isBlank()) {
                return null;
            }
            try {
                var amount = new BigDecimal(fields[2].trim()).setScale(2,RoundingMode.UNNECESSARY);
                if (amount.signum()<0) return null;
                sum = sum.add(amount);
            } catch (NumberFormatException | ArithmeticException e) {
                return null;
            }
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    private static String execShareNo(ExecutionRow exec) {
        return exec == null ? null : exec.shareNo();
    }

    private record ExecutionRow(long id, String orderNo, String shareNo, String status, String receiversJson) {}
    private record ShareRow(long id, String shareNo, String orderNo, String partyType, BigDecimal amount) {}
    private record RollbackRow(long id, String rollbackNo, String shareNo, String orderNo, BigDecimal amount) {}
}
