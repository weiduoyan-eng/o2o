package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.VoiceCallRequest;
import com.o2o.trade.dto.VoiceCallResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 语音外呼：POST /api/v1/voice-calls 发起外呼，GET /api/v1/voice-calls/{id} 查询外呼结果。
 * 发起时校验手机号、仓库与订单归属，写 t_voice_call 外呼记录与 t_op_log 审计；
 * 同步写 t_delivery_escalation_log 供履约报表统计外呼次数（remark 带 VOICE_CALL_API 标记避免重复计数）。
 * WAREHOUSE 角色仅可对 owner_id 与自身 userId 匹配的仓库发起或查询外呼。
 */
@Service
public class VoiceCallService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern MASKED_PHONE_PATTERN = Pattern.compile("^1[3-9]\\d\\*{4}\\d{4}$");
    private static final String DEFAULT_TEMPLATE = "WAREHOUSE_ACCEPT_TIMEOUT";
    private static final DateTimeFormatter CALL_ID_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;
    private final com.o2o.common.SandboxChannels channels;

    public VoiceCallService(JdbcTemplate jdbc, com.o2o.common.SandboxChannels channels) {
        this.channels=channels;
        this.jdbc = jdbc;
    }

    @Transactional
    public VoiceCallResponse call(VoiceCallRequest request, String idempotencyKey) {
        return callForDelivery(request, idempotencyKey, null);
    }

    @Transactional
    public VoiceCallResponse callForDelivery(VoiceCallRequest request, String idempotencyKey, String selected) {
        if (request == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "request body is required");
        }
        String phone = trim(request.getPhone());
        String warehouseId = trim(request.getWarehouseId());
        String orderNo = trim(request.getOrderNo());
        String template = trim(request.getTemplate());
        if (phone == null || warehouseId == null || orderNo == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "phone, warehouseId and orderNo are required");
        }
        if (!PHONE_PATTERN.matcher(phone).matches() && !MASKED_PHONE_PATTERN.matcher(phone).matches()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid phone: " + phone);
        }
        Long warehousePk;
        try {
            warehousePk = Long.parseLong(warehouseId);
            if (warehousePk <= 0) throw new NumberFormatException("non-positive");
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid warehouseId: " + warehouseId);
        }
        if (template == null || template.isBlank()) template = DEFAULT_TEMPLATE;
        if (template.length() > 64) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "template must not exceed 64 characters");
        }

        String key = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();
        if (key != null) {
            List<String> existing = jdbc.query(
                    "SELECT call_id FROM t_voice_call WHERE idempotency_key = ?",
                    (rs, n) -> rs.getString("call_id"), key);
            if (!existing.isEmpty()) {
                throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT, "Idempotency-Key already used");
            }
        }

        List<Long> warehouseRows = jdbc.query(
                "SELECT id FROM t_warehouse WHERE id = ? AND deleted = 0",
                (rs, n) -> rs.getLong("id"), warehousePk);
        if (warehouseRows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "warehouse not found: " + warehouseId);
        }

        UserContext.CurrentUser current = UserContext.get();
        if (current != null && current.role() == Role.WAREHOUSE) {
            List<Long> owned = jdbc.query(
                    "SELECT id FROM t_warehouse WHERE owner_id = ? AND deleted = 0",
                    (rs, n) -> rs.getLong("id"), current.userId());
            if (!owned.contains(warehousePk)) {
                throw new BizException(ErrorCode.FORBIDDEN, "warehouse does not belong to current user");
            }
        }

        List<String> orderRows = jdbc.query(
                "SELECT warehouse_id FROM t_order WHERE order_no = ?",
                (rs, n) -> rs.getString("warehouse_id"), orderNo);
        if (orderRows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + orderNo);
        }
        String orderWarehouseId = orderRows.get(0);
        if (!warehouseId.equals(orderWarehouseId)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER,
                    "order " + orderNo + " does not belong to warehouse " + warehouseId);
        }

        List<String> deliveryRows = jdbc.query(
                "SELECT delivery_no FROM t_delivery WHERE order_no = ? AND (? IS NULL OR delivery_no = ?) ORDER BY id DESC LIMIT 1",
                (rs, n) -> rs.getString("delivery_no"), orderNo, selected, selected);
        if (selected != null && deliveryRows.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND);
        String deliveryNo = deliveryRows.isEmpty() ? "" : deliveryRows.get(0);

        String maskedPhone = maskPhone(phone);
        String callId = "VC-" + LocalDateTime.now().format(CALL_ID_FMT) + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
        LocalDateTime now = LocalDateTime.now();
        Timestamp nowTs = Timestamp.valueOf(now);
        int durationSeconds = 18;
        String callResult = "MOCK_DIALED";
        String status = "CALLED";
        if (channels.enabled()) {
            if (key == null || !PHONE_PATTERN.matcher(phone).matches())
                throw new BizException(ErrorCode.INVALID_PARAMETER,"Sandbox voice needs a full phone and idempotency key");
            var result = channels.call("voice","dial","voice:"+key,
                    Map.of("orderNo",orderNo,"warehouseId",warehouseId,"phone",phone,"template",template));
            callResult = com.o2o.common.SandboxChannels.requireText(result,"callResult");
            durationSeconds = result.path("durationSeconds").asInt(-1);
            if (durationSeconds<0 || durationSeconds>3600 || callResult.length()>32)
                throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Invalid voice response");
        }
        String operator = current == null ? "SYSTEM" : current.role() + ":" + current.userId();
        String operatorRole = current == null ? "SYSTEM" : current.role().name();
        String remark = "仓库接单超时语音外呼 · " + template + " · " + maskedPhone;

        jdbc.update("INSERT INTO t_voice_call "
                        + "(id, call_id, phone, warehouse_id, order_no, delivery_no, template, status, "
                        + "duration_seconds, call_result, idempotency_key, remark, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), callId, maskedPhone, warehouseId, orderNo, deliveryNo,
                template, status, durationSeconds, callResult, key, remark, nowTs);

        jdbc.update("INSERT INTO t_op_log "
                        + "(id, order_no, from_status, to_status, operator, operator_role, action, remark, created_at) "
                        + "VALUES (?, ?, NULL, NULL, ?, ?, 'VOICE_CALL', ?, ?)",
                BusinessNumber.nextId(), orderNo, operator, operatorRole, remark, nowTs);

        jdbc.update("INSERT INTO t_delivery_escalation_log "
                        + "(id, delivery_no, order_no, action, reason, provider_before, provider_after, "
                        + "tip_amount, call_result, idempotency_key, remark, created_at) "
                        + "VALUES (?, ?, ?, 'VOICE_CALL', 'WAREHOUSE_TIMEOUT', NULL, NULL, 0.00, ?, ?, ?, ?)",
                BusinessNumber.nextId(), deliveryNo, orderNo, callResult, selected == null ? null : key, "VOICE_CALL_API:" + callId, nowTs);

        return new VoiceCallResponse(callId, maskedPhone, warehouseId, orderNo, status, template,
                now.format(TS_FMT), durationSeconds, callResult, deliveryNo.isEmpty() ? null : deliveryNo);
    }

    /** GET /api/v1/voice-calls/{id} · 按外呼单号或数字主键查询外呼结果 */
    public VoiceCallResponse get(String id) {
        String key = trim(id);
        if (key == null || key.isEmpty() || key.length() > 64) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid voice call id");
        }
        List<Map<String, Object>> rows;
        if (key.matches("\\d+")) {
            long pk;
            try {
                pk = Long.parseLong(key);
            } catch (NumberFormatException e) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid voice call id: " + key);
            }
            rows = jdbc.queryForList("SELECT * FROM t_voice_call WHERE call_id = ? OR id = ?", key, pk);
        } else {
            rows = jdbc.queryForList("SELECT * FROM t_voice_call WHERE call_id = ?", key);
        }
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "voice call not found: " + key);
        }
        Map<String, Object> row = rows.get(0);
        String warehouseId = str(row.get("warehouse_id"));

        UserContext.CurrentUser current = UserContext.get();
        if (current != null && current.role() == Role.WAREHOUSE) {
            List<Long> owned = jdbc.query(
                    "SELECT id FROM t_warehouse WHERE owner_id = ? AND deleted = 0",
                    (rs, n) -> rs.getLong("id"), current.userId());
            long whPk;
            try {
                whPk = Long.parseLong(warehouseId);
            } catch (NumberFormatException e) {
                throw new BizException(ErrorCode.FORBIDDEN, "voice call does not belong to current warehouse");
            }
            if (!owned.contains(whPk)) {
                throw new BizException(ErrorCode.FORBIDDEN, "voice call does not belong to current warehouse");
            }
        }

        String callAt = row.get("created_at") instanceof LocalDateTime date
                ? date.format(TS_FMT) : row.get("created_at") instanceof Timestamp ts
                ? ts.toLocalDateTime().format(TS_FMT) : null;
        String deliveryNo = str(row.get("delivery_no"));
        int duration = row.get("duration_seconds") instanceof Number n ? n.intValue() : 0;
        return new VoiceCallResponse(str(row.get("call_id")), str(row.get("phone")), warehouseId,
                str(row.get("order_no")), str(row.get("status")), str(row.get("template")),
                callAt, duration, str(row.get("call_result")),
                deliveryNo == null || deliveryNo.isEmpty() ? null : deliveryNo);
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String maskPhone(String phone) {
        if (MASKED_PHONE_PATTERN.matcher(phone).matches()) return phone;
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
