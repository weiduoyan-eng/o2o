package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.DeliveryEscalateRequest;
import com.o2o.trade.dto.DeliveryTipRequest;
import com.o2o.trade.dto.VoiceCallRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * POST /api/v1/deliveries/{deliveryNo}/escalate · 聚合配送超时治理。
 * 仓库接单超时（WAREHOUSE_TIMEOUT）触发语音外呼；骑手发单超时（RIDER_TIMEOUT）
 * 从配置中心读取小额加价金额追加小费，或切换备用运力重发。
 * 所有治理动作落 t_delivery_escalation_log 审计，切换运力同步写 t_delivery_attempt。
 */
@Service
public class DeliveryEscalationService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryEscalationService.class);

    private static final Set<String> ACTIONS = Set.of("VOICE_CALL", "ADD_TIP", "SWITCH_PROVIDER");
    private static final Set<String> REASONS = Set.of("WAREHOUSE_TIMEOUT", "RIDER_TIMEOUT");
    private static final Set<String> ACTIVE_STATUS = Set.of(
            "CREATED", "WAIT_ACCEPT", "ACCEPTED", "PICKING", "WAIT_PICKUP", "DELIVERING");
    private static final String STATUS_IN_SQL = "('CREATED','WAIT_ACCEPT','ACCEPTED','PICKING','WAIT_PICKUP','DELIVERING')";
    private static final List<String> PROVIDER_CHAIN = List.of("PAOTUI-A", "PAOTUI-B");

    private final JdbcTemplate jdbc;
    private final DeliveryTipService deliveryTipService;
    private final VoiceCallService calls;
    private final BigDecimal escalationTipAmount;
    private final boolean voiceCallEnabled;
    private final boolean mockEnabled;
    private final SandboxDelivery sandbox;

    public DeliveryEscalationService(JdbcTemplate jdbc, SandboxDelivery sandbox,
                                     DeliveryTipService deliveryTipService, VoiceCallService calls,
                                     @Value("${o2o.delivery.escalation.tip-amount:2.00}") String escalationTipAmount,
                                     @Value("${o2o.delivery.escalation.voice-call-enabled:true}") boolean voiceCallEnabled,
                                     @Value("${o2o.mock.enabled:true}") boolean mockEnabled) {
        this.jdbc = jdbc;
        this.sandbox=sandbox;
        this.calls = calls;
        this.deliveryTipService = deliveryTipService;
        this.escalationTipAmount = new BigDecimal(escalationTipAmount).setScale(2, RoundingMode.HALF_UP);
        this.voiceCallEnabled = voiceCallEnabled;
        this.mockEnabled = mockEnabled;
    }

    @Transactional
    public void escalate(String deliveryNo, DeliveryEscalateRequest request,
                         String idempotencyKey, String failProviderHeader) {
        if (deliveryNo == null || deliveryNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "deliveryNo is required");
        }
        String no = deliveryNo.trim();
        String action = request == null || request.getAction() == null ? "" : request.getAction().trim().toUpperCase(Locale.ROOT);
        String reason = request == null || request.getReason() == null ? "" : request.getReason().trim().toUpperCase(Locale.ROOT);
        if (!ACTIONS.contains(action)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid action: " + action);
        }
        if (!REASONS.contains(reason)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid reason: " + reason);
        }
        // 对齐框架 §6.4：仓库接单超时→语音外呼；骑手发单超时→加价或切换备用运力
        boolean reasonMatched = ("VOICE_CALL".equals(action) && "WAREHOUSE_TIMEOUT".equals(reason))
                || (!"VOICE_CALL".equals(action) && "RIDER_TIMEOUT".equals(reason));
        if (!reasonMatched) {
            throw new BizException(ErrorCode.INVALID_PARAMETER,
                    "action " + action + " does not match reason " + reason);
        }

        String key = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();
        if (key != null) {
            List<EscalationRow> logged = jdbc.query(
                    "SELECT delivery_no, action FROM t_delivery_escalation_log WHERE idempotency_key = ?",
                    (rs, n) -> new EscalationRow(rs.getString("delivery_no"), rs.getString("action")), key);
            if (!logged.isEmpty()) {
                if (!no.equals(logged.get(0).deliveryNo()) || !action.equals(logged.get(0).action())) {
                    throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT,
                            "Idempotency-Key already used by another escalation");
                }
                log.info("Escalation idempotent replay: deliveryNo={}, action={}, key={}", no, action, key);
                return;
            }
        }

        List<DeliveryRow> rows = jdbc.query(
                "SELECT order_no, provider, status, attempts FROM t_delivery WHERE delivery_no = ? FOR UPDATE",
                (rs, n) -> new DeliveryRow(rs.getString("order_no"), rs.getString("provider"),
                        rs.getString("status"), rs.getInt("attempts")), no);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "delivery not found: " + no);
        }
        DeliveryRow delivery = rows.get(0);
        if (!ACTIVE_STATUS.contains(delivery.status())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "delivery is not active in status: " + delivery.status());
        }

        String providerBefore = delivery.provider();
        String providerAfter = providerBefore;
        BigDecimal tipAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        switch (action) {
            case "VOICE_CALL" -> {
                if (!voiceCallEnabled) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "Voice calls disabled");
                var call = jdbc.queryForObject("SELECT o.warehouse_id,w.phone FROM t_order o "
                                + "JOIN t_warehouse w ON w.id=o.warehouse_id WHERE o.order_no=?",
                        (rs,n) -> {
                            var req = new VoiceCallRequest();
                            req.setWarehouseId(rs.getString(1));
                            req.setPhone(rs.getString(2));
                            req.setOrderNo(delivery.orderNo());
                            return req;
                        }, delivery.orderNo());
                // The voice service also writes the escalation audit, counted once in reports.
                calls.callForDelivery(call, key, no);
                return;
            }
            case "ADD_TIP" -> {
                DeliveryTipRequest tipRequest = new DeliveryTipRequest();
                tipRequest.setAmount(escalationTipAmount.toPlainString());
                deliveryTipService.tip(no, tipRequest, key);
                tipAmount = escalationTipAmount;
            }
            case "SWITCH_PROVIDER" -> {
                int idx = PROVIDER_CHAIN.indexOf(providerBefore);
                if (idx < 0 || idx + 1 >= PROVIDER_CHAIN.size()) {
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                            "no backup provider available after " + providerBefore);
                }
                providerAfter = PROVIDER_CHAIN.get(idx + 1);
                String failProvider = mockEnabled && failProviderHeader != null && !failProviderHeader.isBlank()
                        ? failProviderHeader.trim().toUpperCase(Locale.ROOT) : "";
                if (!failProvider.isEmpty()
                        && ("ALL".equals(failProvider) || providerAfter.equals(failProvider))) {
                    throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,
                            "backup provider unavailable: " + providerAfter);
                }
                if (sandbox.enabled()) sandbox.switchProvider(no,providerBefore,providerAfter);
                LocalDateTime now = LocalDateTime.now();
                int updated = jdbc.update(
                        "UPDATE t_delivery SET provider = ?, attempts = attempts + 1, updated_at = ? "
                                + "WHERE delivery_no = ? AND status IN " + STATUS_IN_SQL,
                        providerAfter, Timestamp.valueOf(now), no);
                if (updated != 1) {
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                            "delivery status changed concurrently: " + no);
                }
                jdbc.update("INSERT INTO t_delivery_attempt "
                                + "(id, order_no, provider, attempt_no, status, reason, created_at) "
                                + "VALUES (?, ?, ?, ?, 'SUCCESS', ?, ?)",
                        BusinessNumber.nextId(), delivery.orderNo(), providerAfter, delivery.attempts() + 1,
                        "SWITCH_PROVIDER:" + providerBefore + "->" + providerAfter, Timestamp.valueOf(now));
                log.info("Escalation provider switched: deliveryNo={}, {} -> {}", no, providerBefore, providerAfter);
            }
            default -> throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid action: " + action);
        }

        jdbc.update("INSERT INTO t_delivery_escalation_log "
                        + "(id, delivery_no, order_no, action, reason, provider_before, provider_after, "
                        + "tip_amount, call_result, idempotency_key, remark, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), no, delivery.orderNo(), action, reason, providerBefore, providerAfter,
                tipAmount, null, key, reason + "/" + action, Timestamp.valueOf(LocalDateTime.now()));
    }

    private record DeliveryRow(String orderNo, String provider, String status, int attempts) {}
    private record EscalationRow(String deliveryNo, String action) {}
}
