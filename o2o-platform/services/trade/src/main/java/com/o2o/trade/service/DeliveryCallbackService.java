package com.o2o.trade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.CallbackSignUtil;
import com.o2o.common.ErrorCode;
import com.o2o.common.BizException;
import com.o2o.trade.dto.DeliveryCallbackRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

/**
 * POST /api/v1/callbacks/delivery · 跑腿平台配送状态与轨迹回调：
 * 验签（含 DELIVERY 类型前缀）+ 5 分钟时间窗 + 幂等认领 + 异常落库告警。
 * 只有已应用事件或其相同重放才返回成功。
 */
@Service
public class DeliveryCallbackService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryCallbackService.class);
    private static final Set<String> STATUSES = Set.of(
            "ACCEPTED", "PICKED", "DELIVERING", "SIGNED", "CANCELLED");

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final DeliveryCallbackApplyService applyService;
    private final String callbackSecret;

    public DeliveryCallbackService(JdbcTemplate jdbc, ObjectMapper objectMapper,
                                   DeliveryCallbackApplyService applyService,
                                   @Value("${o2o.callback.secret:" + CallbackSignUtil.DEFAULT_SECRET + "}") String callbackSecret) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.applyService = applyService;
        this.callbackSecret = callbackSecret;
    }

    public void handle(String sign, String timestamp, DeliveryCallbackRequest request) {
        String deliveryNo = clean(request == null ? null : request.getDeliveryNo());
        String status = clean(request == null ? null : request.getStatus());
        String occurredAt = clean(request == null ? null : request.getOccurredAt());
        Double lng = request == null || request.getLocation() == null ? null : request.getLocation().getLng();
        Double lat = request == null || request.getLocation() == null ? null : request.getLocation().getLat();
        String lngStr = lng == null ? "" : String.valueOf(lng);
        String latStr = lat == null ? "" : String.valueOf(lat);
        String rawJson = toJson(request);

        if (!CallbackSignUtil.verifyDelivery(callbackSecret, timestamp, deliveryNo, status,
                occurredAt, lngStr, latStr, sign)) {
            String reason = CallbackSignUtil.timestampValid(timestamp) ? "INVALID_SIGN" : "TIMESTAMP_EXPIRED";
            log.warn("delivery callback rejected: {} deliveryNo={} status={}", reason, deliveryNo, status);
            recordLog(null, deliveryNo, status, sign, "IGNORED", reason, null, rawJson);
            throw new BizException(ErrorCode.INVALID_SIGNATURE);
        }
        if (deliveryNo.isEmpty() || !STATUSES.contains(status)) {
            log.warn("delivery callback invalid body: deliveryNo={} status={}", deliveryNo, status);
            recordLog(null, deliveryNo, status, sign, "IGNORED", "INVALID_BODY", null, rawJson);
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        }
        if ((lng == null) != (lat == null) || (lng != null && (!Double.isFinite(lng) || !Double.isFinite(lat) || Math.abs(lng)>180 || Math.abs(lat)>90))) {
            recordLog(null, deliveryNo, status, sign, "IGNORED", "INVALID_LOCATION", null, rawJson);
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        }

        String idemKey = "DELIVERY:" + deliveryNo + ":" + status + ":" + occurredAt + ":" + lngStr + ":" + latStr;
        long logId = BusinessNumber.nextId();
        try {
            int inserted = jdbc.update(
                    "INSERT INTO t_callback_log (id, callback_type, idem_key, delivery_no, result, "
                            + "sign, status, raw_json, created_at) "
                            + "VALUES (?, 'DELIVERY', ?, ?, ?, ?, 'RECEIVED', ?, CURRENT_TIMESTAMP)",
                    logId, idemKey, deliveryNo, status, sign, rawJson);
            if (inserted != 1) {
                throw new BizException(ErrorCode.INTERNAL_ERROR);
            }
        } catch (DuplicateKeyException e) {
            log.info("duplicate delivery callback ignored: deliveryNo={} status={}", deliveryNo, status);
            CallbackOutcome.replay(jdbc, idemKey, rawJson);
            return;
        }

        try {
            applyService.apply(logId, deliveryNo, status, occurredAt, lng, lat, rawJson);
        } catch (Exception e) {
            log.error("delivery callback apply failed: deliveryNo={} status={}", deliveryNo, status, e);
            jdbc.update("UPDATE t_callback_log SET idem_key = NULL, status = 'ERROR', reason = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ?", "EXCEPTION: " + e.getClass().getSimpleName(), logId);
            if (e instanceof BizException business) throw business;
            throw new BizException(ErrorCode.INTERNAL_ERROR);
        }
        CallbackOutcome.verify(jdbc, logId);
    }

    private void recordLog(String idemKey, String deliveryNo, String status, String sign,
                           String logStatus, String reason, String orderNo, String rawJson) {
        jdbc.update("INSERT INTO t_callback_log (id, callback_type, idem_key, delivery_no, result, "
                        + "sign, status, reason, order_no, raw_json, created_at) "
                        + "VALUES (?, 'DELIVERY', ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                BusinessNumber.nextId(), idemKey, emptyToNull(deliveryNo), emptyToNull(status),
                emptyToNull(sign), logStatus, reason, orderNo, rawJson);
    }

    private String toJson(DeliveryCallbackRequest request) {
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
