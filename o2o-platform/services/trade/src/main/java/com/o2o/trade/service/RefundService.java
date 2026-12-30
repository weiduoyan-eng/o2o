package com.o2o.trade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.RefundRequest;
import com.o2o.trade.dto.RefundResponse;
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
import java.util.Set;

/**
 * 申请退款（支付后状态）：校验退款原因/凭证/金额，创建售后仲裁单并置订单为 REFUNDING。
 * 通过后原路退款，V2 同步触发分账回退（由对账/清分域处理）。
 */
@Service
public class RefundService {

    private static final Set<String> REFUNDABLE_STATUS = Set.of(
            "WAIT_ACCEPT", "PICKING", "WAIT_PICKUP", "DELIVERING", "COMPLETED");
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final StatusLogRecorder statusLogRecorder;

    public RefundService(JdbcTemplate jdbc, ObjectMapper objectMapper, StatusLogRecorder statusLogRecorder) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Transactional
    public RefundResponse apply(String orderNo, RefundRequest request, String idempotencyKey, String userId) {
        if (userId == null || userId.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "login required");
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        if (request == null || request.getReason() == null || request.getReason().isBlank()
                || request.getReason().length() > 500) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "reason is required (<=500 chars)");
        }
        String no = orderNo.trim();
        String reason = request.getReason().trim();
        List<String> evidence = normalizeEvidence(request.getEvidence());
        String evidenceJson = toJson(evidence);

        List<OrderRow> orders = jdbc.query(
                "SELECT status, pay_amount FROM t_order WHERE order_no = ? AND user_id = ? FOR UPDATE",
                (rs, n) -> new OrderRow(rs.getString("status"), rs.getBigDecimal("pay_amount")),
                no, userId);
        if (orders.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        OrderRow order = orders.get(0);
        if (!REFUNDABLE_STATUS.contains(order.status())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "order is not refundable in status: " + order.status());
        }

        BigDecimal amount;
        if (request.getAmount() == null || request.getAmount().isBlank()) {
            amount = order.payAmount();
        } else {
            try {
                amount = new BigDecimal(request.getAmount().trim());
            } catch (NumberFormatException e) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid refund amount");
            }
            if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.compareTo(order.payAmount()) > 0
                    || amount.stripTrailingZeros().scale() > 2) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "refund amount must be in (0, payAmount]");
            }
            amount = amount.setScale(2, RoundingMode.HALF_UP);
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            List<RefundResponse> existing = jdbc.query(
                    "SELECT order_no, refund_no, amount FROM t_refund WHERE idempotency_key = ? AND user_id = ?",
                    (rs, n) -> new RefundResponse(rs.getString("order_no"), "REFUNDING",
                            rs.getString("refund_no"), money(rs.getBigDecimal("amount"))),
                    idempotencyKey, userId);
            if (!existing.isEmpty()) {
                return existing.get(0);
            }
        }

        int updated = jdbc.update(
                "UPDATE t_order SET status = 'REFUNDING' WHERE order_no = ? AND user_id = ? AND status IN ("
                        + "?, ?, ?, ?, ?)",
                no, userId, "WAIT_ACCEPT", "PICKING", "WAIT_PICKUP", "DELIVERING", "COMPLETED");
        if (updated != 1) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "order is not refundable");
        }

        LocalDateTime now = LocalDateTime.now();
        String refundNo = BusinessNumber.next("R");
        jdbc.update("INSERT INTO t_refund (id, refund_no, order_no, user_id, amount, reason, evidence_json, "
                        + "status, idempotency_key, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 'ARBITRATING', ?, ?)",
                BusinessNumber.nextId(), refundNo, no, userId, amount, reason, evidenceJson,
                idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey,
                Timestamp.valueOf(now));
        statusLogRecorder.record(no, order.status(), "REFUNDING", "USER", "申请退款: " + reason);
        return new RefundResponse(no, "REFUNDING", refundNo, money(amount));
    }

    private static List<String> normalizeEvidence(List<String> evidence) {
        if (evidence == null || evidence.isEmpty()) {
            return List.of();
        }
        if (evidence.size() > 9) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "evidence allows at most 9 images");
        }
        List<String> result = new ArrayList<>();
        for (String url : evidence) {
            if (url == null || url.isBlank()) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "evidence url must not be blank");
            }
            result.add(url.trim());
        }
        return result;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "failed to serialize evidence");
        }
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private record OrderRow(String status, BigDecimal payAmount) {}
}
