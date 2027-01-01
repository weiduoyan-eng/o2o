package com.o2o.trade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.CallbackSignUtil;
import com.o2o.common.ErrorCode;
import com.o2o.common.BizException;
import com.o2o.trade.dto.RefundCallbackRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * POST /api/v1/callbacks/refund · 三方退款结果回调：验签（REFUND 类型前缀）+ 5 分钟时间窗
 * 只有已应用事件或其相同重放才返回成功。
 */
@Service
public class RefundCallbackService {

    private static final Logger log = LoggerFactory.getLogger(RefundCallbackService.class);
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final RefundCallbackApplyService applyService;
    private final String callbackSecret;

    public RefundCallbackService(JdbcTemplate jdbc, ObjectMapper objectMapper,
                                 RefundCallbackApplyService applyService,
                                 @Value("${o2o.callback.secret:" + CallbackSignUtil.DEFAULT_SECRET + "}") String callbackSecret) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.applyService = applyService;
        this.callbackSecret = callbackSecret;
    }

    public void handle(String sign, String timestamp, RefundCallbackRequest request) {
        String refundNo = clean(request == null ? null : request.getRefundNo());
        String orderNo = clean(request == null ? null : request.getOrderNo());
        String result = clean(request == null ? null : request.getResult());
        String amount = clean(request == null ? null : request.getAmount());
        String rawJson = toJson(request);

        if (!CallbackSignUtil.verifyRefund(callbackSecret, timestamp, refundNo, orderNo, result, amount, sign)) {
            String reason = CallbackSignUtil.timestampValid(timestamp) ? "INVALID_SIGN" : "TIMESTAMP_EXPIRED";
            log.warn("refund callback rejected: {} refundNo={} orderNo={}", reason, refundNo, orderNo);
            recordLog(null, refundNo, orderNo, result, amount, sign, "IGNORED", reason, rawJson);
            throw new BizException(ErrorCode.INVALID_SIGNATURE);
        }
        if (refundNo.isEmpty() || orderNo.isEmpty()
                || !("SUCCESS".equals(result) || "FAIL".equals(result)) || amount.isEmpty()) {
            log.warn("refund callback invalid body: refundNo={} orderNo={} result={} amount={}",
                    refundNo, orderNo, result, amount);
            recordLog(null, refundNo, orderNo, result, amount, sign, "IGNORED", "INVALID_BODY", rawJson);
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        }
        BigDecimal refundAmount;
        try {
            refundAmount = new BigDecimal(amount).setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException e) {
            recordLog(null, refundNo, orderNo, result, amount, sign, "IGNORED", "INVALID_AMOUNT", rawJson);
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        }
        if (refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            recordLog(null, refundNo, orderNo, result, amount, sign, "IGNORED", "INVALID_AMOUNT", rawJson);
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        }

        String idemKey = "REFUND:" + refundNo + ":" + result;
        long logId = BusinessNumber.nextId();
        try {
            int inserted = jdbc.update(
                    "INSERT INTO t_callback_log (id, callback_type, idem_key, refund_no, order_no, result, "
                            + "amount, sign, status, raw_json, created_at) "
                            + "VALUES (?, 'REFUND', ?, ?, ?, ?, ?, ?, 'RECEIVED', ?, CURRENT_TIMESTAMP)",
                    logId, idemKey, refundNo, orderNo, result, refundAmount, sign, rawJson);
            if (inserted != 1) {
                throw new BizException(ErrorCode.INTERNAL_ERROR);
            }
        } catch (DuplicateKeyException e) {
            log.info("duplicate refund callback ignored: refundNo={} orderNo={}", refundNo, orderNo);
            CallbackOutcome.replay(jdbc, idemKey, rawJson);
            return;
        }

        try {
            applyService.apply(logId, refundNo, orderNo, result, refundAmount, rawJson);
        } catch (Exception e) {
            log.error("refund callback apply failed: refundNo={} orderNo={}", refundNo, orderNo, e);
            jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'ERROR', reason = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ?", "EXCEPTION: " + e.getClass().getSimpleName(), logId);
            if (e instanceof BizException known) throw known;
            throw new BizException(ErrorCode.INTERNAL_ERROR);
        }
        CallbackOutcome.verify(jdbc, logId);
    }

    private void recordLog(String idemKey, String refundNo, String orderNo, String result, String amount,
                           String sign, String status, String reason, String rawJson) {
        jdbc.update("INSERT INTO t_callback_log (id, callback_type, idem_key, refund_no, order_no, result, "
                        + "amount, sign, status, reason, raw_json, created_at) "
                        + "VALUES (?, 'REFUND', ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                BusinessNumber.nextId(), idemKey, emptyToNull(refundNo), emptyToNull(orderNo),
                emptyToNull(result), decimalOrNull(amount), emptyToNull(sign), status, reason, rawJson);
    }

    private static BigDecimal decimalOrNull(String amount) {
        if (amount == null || amount.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(amount.trim()).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    private String toJson(RefundCallbackRequest request) {
        try {
            return objectMapper.writeValueAsString(request == null ? Map.of() : request);
        } catch (Exception e) {
            return "{}";
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
    public String orderStatus(String orderNo) {
        return jdbc.queryForObject("SELECT status FROM t_order WHERE order_no = ?", String.class, orderNo);
    }
}
