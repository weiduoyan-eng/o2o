package com.o2o.trade.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.ProfitShareExecuteRequest;
import com.o2o.trade.dto.ProfitShareExecuteResponse;
import com.o2o.trade.dto.ProfitShareReceiver;
import com.o2o.trade.dto.ProfitShareRollbackRequest;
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
 * V2 电商收付通分账与回退：
 * - POST /api/v2/profit-share/execute  : 签收 24h 后延迟队列触发，资金分给二级商户（分仓 / 市场部），重复触发幂等
 * - POST /api/v2/profit-share/rollback : 退款时按订单快照比例追回已分账金额，重复触发幂等
 */
@Service
public class ProfitShareService {

    private static final Map<String, String> RATIO_KEY = Map.of(
            "WAREHOUSE", "warehouse", "MARKET", "market", "HQ", "hq");
    private static final List<String> SECONDARY_PARTIES = List.of("WAREHOUSE", "MARKET");

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final StatusLogRecorder statusLogRecorder;

    public ProfitShareService(JdbcTemplate jdbc, ObjectMapper objectMapper,
                              StatusLogRecorder statusLogRecorder) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Transactional
    public ProfitShareExecuteResponse execute(ProfitShareExecuteRequest request, String idempotencyKey,
                                              boolean skipDelay, String failProvider) {
        if (request == null || isBlank(request.getOrderNo())) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String key = trim(idempotencyKey);
        if (key.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "Idempotency-Key is required");
        }
        String orderNo = trim(request.getOrderNo());

        ProfitShareExecuteResponse existing = findExecutionByKey(key);
        if (existing != null) {
            if (!orderNo.equals(existing.getOrderNo())) throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT);
            return existing;
        }
        existing = findExecutionByOrder(orderNo);
        if (existing != null) {
            return existing;
        }

        List<OrderRow> orders = jdbc.query(
                "SELECT order_no, status, pay_amount FROM t_order WHERE order_no = ?",
                (rs, n) -> new OrderRow(rs.getString("order_no"), rs.getString("status"),
                        rs.getBigDecimal("pay_amount")),
                orderNo);
        if (orders.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + orderNo);
        }
        String orderStatus = orders.get(0).status();
        if (!"COMPLETED".equals(orderStatus) && !"REFUNDED".equals(orderStatus)) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "order is not completed for profit share: " + orderStatus);
        }

        List<ShareRow> shares = loadShares(orderNo);
        if (shares.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "no profit share schedule for order: " + orderNo);
        }
        List<ShareRow> pendingSecondary = shares.stream()
                .filter(s -> SECONDARY_PARTIES.contains(s.partyType()) && "PENDING".equals(s.status()))
                .toList();
        if (pendingSecondary.isEmpty()) {
            boolean anyActive = shares.stream().anyMatch(s -> "PENDING".equals(s.status()) || "SHARED".equals(s.status()));
            if (!anyActive) {
                throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "profit share already rolled back: " + orderNo);
            }
            // 已分账但无执行单（历史数据），按幂等成功返回
            return recordExecution(orderNo, key, "PS-" + orderNo.substring(Math.max(0, orderNo.length() - 8)),
                    List.of(), "SUCCESS");
        }

        LocalDateTime now = LocalDateTime.now();
        if (!skipDelay) {
            Timestamp earliest = pendingSecondary.stream()
                    .map(ShareRow::triggerAt)
                    .max(Timestamp::compareTo)
                    .orElse(null);
            if (earliest != null && earliest.toLocalDateTime().isAfter(now)) {
                throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                        "profit share not due until " + earliest.toLocalDateTime()
                                + " (24h after receipt; dev header X-Mock-Skip-Delay=true to bypass)");
            }
        }

        if ("PROFIT_SHARE".equalsIgnoreCase(trim(failProvider))) {
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE, "mock profit-share provider unavailable");
        }

        String shareNo = BusinessNumber.next("PS-");
        List<ProfitShareReceiver> receivers = new ArrayList<>();
        for (ShareRow share : pendingSecondary) {
            String merchantId = "MCH-" + (share.partyId() == null ? share.partyType() : share.partyId());
            receivers.add(new ProfitShareReceiver(share.partyType(), merchantId, money(share.amount())));
            jdbc.update("UPDATE t_profit_share SET status = 'SHARED' WHERE id = ?", share.id());
        }
        ProfitShareExecuteResponse response = recordExecution(orderNo, key, shareNo, receivers, "SUCCESS");
        statusLogRecorder.record(orderNo, orderStatus, orderStatus, "SYSTEM",
                "V2 自动分账 " + shareNo + " 已提交，二级商户 " + receivers.size() + " 笔，金额按订单快照比例");
        return response;
    }

    @Transactional
    public String rollback(ProfitShareRollbackRequest request, String failProvider) {
        if (request == null || isBlank(request.getOrderNo()) || isBlank(request.getRefundNo())) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo and refundNo are required");
        }
        String orderNo = trim(request.getOrderNo());
        String refundNo = trim(request.getRefundNo());

        List<RefundRow> refunds = jdbc.query(
                "SELECT order_no, amount, status FROM t_refund WHERE refund_no = ?",
                (rs, n) -> new RefundRow(rs.getString("order_no"), rs.getBigDecimal("amount"),
                        rs.getString("status")),
                refundNo);
        if (refunds.isEmpty() || !orderNo.equals(refunds.get(0).orderNo())) {
            throw new BizException(ErrorCode.NOT_FOUND, "refund not found for order: " + refundNo);
        }
        Integer done = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_profit_share_rollback WHERE refund_no = ?", Integer.class, refundNo);
        if (done != null && done > 0) {
            return jdbc.queryForObject("SELECT rollback_no FROM t_refund WHERE refund_no = ?", String.class, refundNo);
        }

        List<ShareRow> shares = loadShares(orderNo);
        List<ShareRow> active = shares.stream()
                .filter(s -> "PENDING".equals(s.status()) || "SHARED".equals(s.status()))
                .toList();
        if (active.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "No active shares");
        }

        if ("PROFIT_SHARE_ROLLBACK".equalsIgnoreCase(trim(failProvider))) {
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE, "mock profit-share rollback provider unavailable");
        }

        Map<String, BigDecimal> ratios = loadRatios(orderNo);
        BigDecimal refundAmount = refunds.get(0).amount();
        BigDecimal allocated = BigDecimal.ZERO;
        LocalDateTime now = LocalDateTime.now();
        String firstRollbackNo = null;
        for (int i = 0; i < active.size(); i++) {
            ShareRow share = active.get(i);
            BigDecimal ratio = ratios.getOrDefault(RATIO_KEY.getOrDefault(share.partyType(), ""), BigDecimal.ZERO);
            BigDecimal amount = i == active.size() - 1
                    ? refundAmount.subtract(allocated)
                    : refundAmount.multiply(ratio).setScale(2, RoundingMode.HALF_UP);
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            allocated = allocated.add(amount);
            String rollbackNo = BusinessNumber.next("RB");
            if (firstRollbackNo == null) {
                firstRollbackNo = rollbackNo;
            }
            jdbc.update("INSERT INTO t_profit_share_rollback (id, rollback_no, share_no, order_no, refund_no, "
                            + "party_type, amount, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 'ROLLBACKED', ?)",
                    BusinessNumber.nextId(), rollbackNo, share.shareNo(), orderNo, refundNo,
                    share.partyType(), amount, Timestamp.valueOf(now));
            jdbc.update("UPDATE t_profit_share SET status = 'ROLLBACKED', rollback_no = ? WHERE id = ?",
                    rollbackNo, share.id());
            jdbc.update("UPDATE t_settlement_ledger SET status = 'ROLLBACKED' "
                            + "WHERE order_no = ? AND party_type = ? AND status = 'LEDGERED'",
                    orderNo, share.partyType());
        }
        if (firstRollbackNo != null) {
            jdbc.update("UPDATE t_refund SET rollback_no = ? WHERE refund_no = ?", firstRollbackNo, refundNo);
        }
        statusLogRecorder.record(orderNo, "REFUNDING", "REFUNDED", "SYSTEM",
                "V2 分账回退 " + firstRollbackNo + "（退款单 " + refundNo + "），按快照比例追回");
        return firstRollbackNo;
    }

    private ProfitShareExecuteResponse findExecutionByKey(String key) {
        List<ProfitShareExecuteResponse> list = jdbc.query(
                "SELECT order_no, share_no, status, receivers_json FROM t_profit_share_execution "
                        + "WHERE idempotency_key = ?",
                (rs, n) -> decode(rs.getString("order_no"), rs.getString("share_no"),
                        rs.getString("status"), rs.getString("receivers_json")),
                key);
        return list.isEmpty() ? null : list.get(0);
    }

    private ProfitShareExecuteResponse findExecutionByOrder(String orderNo) {
        List<ProfitShareExecuteResponse> list = jdbc.query(
                "SELECT order_no, share_no, status, receivers_json FROM t_profit_share_execution "
                        + "WHERE order_no = ?",
                (rs, n) -> decode(rs.getString("order_no"), rs.getString("share_no"),
                        rs.getString("status"), rs.getString("receivers_json")),
                orderNo);
        return list.isEmpty() ? null : list.get(0);
    }

    private ProfitShareExecuteResponse recordExecution(String orderNo, String key, String shareNo,
                                                       List<ProfitShareReceiver> receivers, String status) {
        String json;
        try {
            json = objectMapper.writeValueAsString(receivers);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "serialize receivers failed");
        }
        jdbc.update("INSERT INTO t_profit_share_execution (id, order_no, share_no, idempotency_key, status, "
                        + "receivers_json, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), orderNo, shareNo, key, status, json, Timestamp.valueOf(LocalDateTime.now()));
        return responseWithSchedule(orderNo, shareNo, status, receivers);
    }

    private ProfitShareExecuteResponse decode(String orderNo, String shareNo, String status, String json) {
        List<ProfitShareReceiver> receivers;
        try {
            receivers = json == null ? List.of()
                    : objectMapper.readValue(json, new TypeReference<List<ProfitShareReceiver>>() {});
        } catch (Exception e) {
            receivers = List.of();
        }
        return responseWithSchedule(orderNo, shareNo, status, receivers);
    }

    private ProfitShareExecuteResponse responseWithSchedule(String orderNo, String shareNo, String status,
                                                           List<ProfitShareReceiver> receivers) {
        var response = new ProfitShareExecuteResponse(orderNo, shareNo, status, receivers);
        Timestamp due = jdbc.queryForObject("SELECT MAX(trigger_at) FROM t_profit_share WHERE order_no = ?", Timestamp.class, orderNo);
        if (due != null) response.setTriggerAt(due.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return response;
    }

    private List<ShareRow> loadShares(String orderNo) {
        return jdbc.query(
                "SELECT p.id, p.share_no, p.party_type, p.amount, p.status, p.trigger_at, "
                        + "COALESCE(l.party_id, p.party_type) AS party_id "
                        + "FROM t_profit_share p "
                        + "LEFT JOIN t_settlement_ledger l ON l.order_no = p.order_no AND l.party_type = p.party_type "
                        + "WHERE p.order_no = ? ORDER BY p.id ASC",
                (rs, n) -> new ShareRow(rs.getLong("id"), rs.getString("share_no"),
                        rs.getString("party_type"), rs.getBigDecimal("amount"), rs.getString("status"),
                        rs.getTimestamp("trigger_at"), rs.getString("party_id")),
                orderNo);
    }

    private Map<String, BigDecimal> loadRatios(String orderNo) {
        List<String> rows = jdbc.query("SELECT split_ratio_json FROM t_order_snapshot WHERE order_no = ?",
                (rs, n) -> rs.getString("split_ratio_json"), orderNo);
        if (rows.isEmpty() || isBlank(rows.get(0))) {
            return Map.of("warehouse", new BigDecimal("0.20"),
                    "market", new BigDecimal("0.05"), "hq", new BigDecimal("0.75"));
        }
        try {
            return objectMapper.readValue(rows.get(0), new TypeReference<Map<String, BigDecimal>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record OrderRow(String orderNo, String status, BigDecimal payAmount) {}
    private record ShareRow(long id, String shareNo, String partyType, BigDecimal amount,
                            String status, Timestamp triggerAt, String partyId) {}
    private record RefundRow(String orderNo, BigDecimal amount, String status) {}
}
