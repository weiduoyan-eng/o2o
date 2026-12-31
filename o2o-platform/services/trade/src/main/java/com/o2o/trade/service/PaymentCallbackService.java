package com.o2o.trade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.CallbackSignUtil;
import com.o2o.common.ErrorCode;
import com.o2o.common.BizException;
import com.o2o.trade.dto.PaymentCallbackRequest;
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
 * POST /api/v1/callbacks/payment · 三方支付回调：验签 + 5 分钟时间窗 + 幂等认领 + 异常落库告警。
 * 只有已应用事件或其相同重放才返回成功。
 */
@Service
public class PaymentCallbackService {

    private static final Logger log = LoggerFactory.getLogger(PaymentCallbackService.class);
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final PaymentCallbackApplyService applyService;
    private final String callbackSecret;

    public PaymentCallbackService(JdbcTemplate jdbc, ObjectMapper objectMapper,
                                  PaymentCallbackApplyService applyService,
                                  @Value("${o2o.callback.secret:" + CallbackSignUtil.DEFAULT_SECRET + "}") String callbackSecret) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.applyService = applyService;
        this.callbackSecret = callbackSecret;
    }

    public void handle(String sign, String timestamp, PaymentCallbackRequest request) {
        String payNo = clean(request == null ? null : request.getPayNo());
        String orderNo = clean(request == null ? null : request.getOrderNo());
        String result = clean(request == null ? null : request.getResult());
        String amount = clean(request == null ? null : request.getAmount());
        String rawJson = toJson(request);

        if (!CallbackSignUtil.verify(callbackSecret, timestamp, payNo, orderNo, result, amount, sign)) {
            String reason = CallbackSignUtil.timestampValid(timestamp) ? "INVALID_SIGN" : "TIMESTAMP_EXPIRED";
            log.warn("payment callback rejected: {} payNo={} orderNo={}", reason, payNo, orderNo);
            recordLog(null, payNo, orderNo, result, amount, sign, "IGNORED", reason, null, rawJson);
            throw new BizException(ErrorCode.INVALID_SIGNATURE);
        }
        if (payNo.isEmpty() || orderNo.isEmpty()
                || !("SUCCESS".equals(result) || "FAIL".equals(result)) || amount.isEmpty()) {
            log.warn("payment callback invalid body: payNo={} orderNo={} result={} amount={}",
                    payNo, orderNo, result, amount);
            recordLog(null, payNo, orderNo, result, amount, sign, "IGNORED", "INVALID_BODY", null, rawJson);
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        }
        BigDecimal paidAmount;
        try {
            paidAmount = new BigDecimal(amount).setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException e) {
            recordLog(null, payNo, orderNo, result, amount, sign, "IGNORED", "INVALID_AMOUNT", null, rawJson);
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        }

        String idemKey = "PAYMENT:" + payNo + ":" + result;
        long logId = BusinessNumber.nextId();
        try {
            int inserted = jdbc.update(
                    "INSERT INTO t_callback_log (id, callback_type, idem_key, pay_no, order_no, result, amount, "
                            + "sign, status, raw_json, created_at) "
                            + "VALUES (?, 'PAYMENT', ?, ?, ?, ?, ?, ?, 'RECEIVED', ?, CURRENT_TIMESTAMP)",
                    logId, idemKey, payNo, orderNo, result, paidAmount, sign, rawJson);
            if (inserted != 1) {
                throw new BizException(ErrorCode.INTERNAL_ERROR);
            }
        } catch (DuplicateKeyException e) {
            log.info("duplicate payment callback ignored: payNo={} orderNo={}", payNo, orderNo);
            CallbackOutcome.replay(jdbc, idemKey, rawJson);
            return;
        }

        try {
            applyService.apply(logId, payNo, orderNo, result, paidAmount,
                    request == null ? null : request.getPaidAt(), rawJson);
        } catch (Exception e) {
            log.error("payment callback apply failed: payNo={} orderNo={}", payNo, orderNo, e);
            jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'ERROR', reason = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ?", "EXCEPTION: " + e.getClass().getSimpleName(), logId);
            throw new BizException(ErrorCode.INTERNAL_ERROR);
        }
        CallbackOutcome.verify(jdbc, logId);
    }

    public boolean deliveryCreated(String payNo) {
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM t_callback_log WHERE callback_type='PAYMENT' AND pay_no=? AND status='APPLIED' AND delivery_no IS NOT NULL",Integer.class,payNo);
        return count!=null && count>0;
    }

    private void recordLog(String idemKey, String payNo, String orderNo, String result, String amount,
                           String sign, String status, String reason, String deliveryNo, String rawJson) {
        jdbc.update("INSERT INTO t_callback_log (id, callback_type, idem_key, pay_no, order_no, result, amount, "
                        + "sign, status, reason, delivery_no, raw_json, created_at) "
                        + "VALUES (?, 'PAYMENT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                BusinessNumber.nextId(), idemKey, emptyToNull(payNo), emptyToNull(orderNo),
                emptyToNull(result), decimalOrNull(amount), emptyToNull(sign), status, reason, deliveryNo, rawJson);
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

    private String toJson(PaymentCallbackRequest request) {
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
}
