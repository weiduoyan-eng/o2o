package com.o2o.trade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.CallbackSignUtil;
import com.o2o.common.ErrorCode;
import com.o2o.common.BizException;
import com.o2o.trade.dto.ProfitShareCallbackRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

/**
 * POST /api/v2/callbacks/profit-share · 支付平台分账 / 回退结果回调：
 * 验签（含 PROFIT_SHARE 类型前缀 + 接收方摘要）+ 5 分钟时间窗 + 幂等认领 + 业务失败入人工队列。
 * 只有已应用事件或其相同重放才返回成功。
 */
@Service
public class ProfitShareCallbackService {

    private static final Logger log = LoggerFactory.getLogger(ProfitShareCallbackService.class);
    private static final Set<String> RESULTS = Set.of("SUCCESS", "FAIL");

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final ProfitShareCallbackApplyService applyService;
    private final String callbackSecret;

    public ProfitShareCallbackService(JdbcTemplate jdbc, ObjectMapper objectMapper,
                                      ProfitShareCallbackApplyService applyService,
                                      @Value("${o2o.callback.secret:" + CallbackSignUtil.DEFAULT_SECRET + "}") String callbackSecret) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.applyService = applyService;
        this.callbackSecret = callbackSecret;
    }

    public void handle(String sign, String timestamp, ProfitShareCallbackRequest request) {
        String shareNo = clean(request == null ? null : request.getShareNo());
        String orderNo = clean(request == null ? null : request.getOrderNo());
        String result = clean(request == null ? null : request.getResult());
        String digest = request == null ? "" : request.receiversDigest();
        String rawJson = toJson(request);

        if (!CallbackSignUtil.verifyProfitShare(callbackSecret, timestamp, shareNo, orderNo,
                result, digest, sign)) {
            String reason = CallbackSignUtil.timestampValid(timestamp) ? "INVALID_SIGN" : "TIMESTAMP_EXPIRED";
            log.warn("profit-share callback rejected: {} shareNo={} orderNo={}", reason, shareNo, orderNo);
            recordLog(null, shareNo, orderNo, result, sign, "IGNORED", reason, rawJson);
            throw new BizException(ErrorCode.INVALID_SIGNATURE);
        }
        if (!RESULTS.contains(result) || (shareNo.isEmpty() && orderNo.isEmpty())) {
            log.warn("profit-share callback invalid body: shareNo={} orderNo={} result={}",
                    shareNo, orderNo, result);
            recordLog(null, shareNo, orderNo, result, sign, "IGNORED", "INVALID_BODY", rawJson);
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        }

        String idemKey = "PROFIT_SHARE:" + shareNo + ":" + orderNo + ":" + result + ":" + digest;
        long logId = BusinessNumber.nextId();
        try {
            int inserted = jdbc.update(
                    "INSERT INTO t_callback_log (id, callback_type, idem_key, share_no, order_no, result, "
                            + "sign, status, raw_json, created_at) "
                            + "VALUES (?, 'PROFIT_SHARE', ?, ?, ?, ?, ?, 'RECEIVED', ?, CURRENT_TIMESTAMP)",
                    logId, idemKey, emptyToNull(shareNo), emptyToNull(orderNo), result, sign, rawJson);
            if (inserted != 1) {
                throw new BizException(ErrorCode.INTERNAL_ERROR);
            }
        } catch (DuplicateKeyException e) {
            log.info("duplicate profit-share callback ignored: shareNo={} orderNo={}", shareNo, orderNo);
            CallbackOutcome.replay(jdbc, idemKey, rawJson);
            return;
        }

        try {
            applyService.apply(logId, emptyToNull(shareNo), emptyToNull(orderNo), result, digest, rawJson);
        } catch (Exception e) {
            log.error("profit-share callback apply failed: shareNo={} orderNo={}", shareNo, orderNo, e);
            jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'ERROR', reason = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ?", "EXCEPTION: " + e.getClass().getSimpleName(), logId);
            throw new BizException(ErrorCode.INTERNAL_ERROR);
        }
        CallbackOutcome.verify(jdbc, logId);
    }

    private void recordLog(String idemKey, String shareNo, String orderNo, String result, String sign,
                           String status, String reason, String rawJson) {
        jdbc.update("INSERT INTO t_callback_log (id, callback_type, idem_key, share_no, order_no, result, "
                        + "sign, status, reason, raw_json, created_at) "
                        + "VALUES (?, 'PROFIT_SHARE', ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                BusinessNumber.nextId(), idemKey, emptyToNull(shareNo), emptyToNull(orderNo),
                emptyToNull(result), emptyToNull(sign), status, reason, rawJson);
    }

    private String toJson(ProfitShareCallbackRequest request) {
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
