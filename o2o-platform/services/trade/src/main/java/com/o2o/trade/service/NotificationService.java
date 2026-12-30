package com.o2o.trade.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.NotificationRequest;
import com.o2o.trade.dto.NotificationResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * POST /api/v1/notifications · 站内信 / 模板消息推送。
 * 校验 userId 与 template，按模板渲染标题与正文，落 t_notification 与 t_op_log 审计；
 * WAREHOUSE 角色仅可向自身 userId 推送，HQ 可推送至任意用户。
 */
@Service
public class NotificationService {

    private static final DateTimeFormatter MSG_ID_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String DEFAULT_CHANNEL = "IN_APP";
    private static final Map<String, String[]> TEMPLATES = Map.of(
            "ORDER_DELIVERING", new String[]{"订单配送中", "订单 ${orderNo} 已由骑手取货，正在为您配送"},
            "ORDER_PICKED_UP", new String[]{"商品已拣货", "订单 ${orderNo} 已拣货完成，等待骑手上门取件"},
            "ORDER_COMPLETED", new String[]{"订单已完成", "订单 ${orderNo} 已签收，感谢使用同城闪送"},
            "WAREHOUSE_ACCEPT_TIMEOUT", new String[]{"仓库接单超时提醒", "订单 ${orderNo} 接单超时，请尽快处理"},
            "PAYMENT_SUCCESS", new String[]{"支付成功", "订单 ${orderNo} 支付成功，金额 ¥${amount}"},
            "REFUND_SUCCESS", new String[]{"退款成功", "订单 ${orderNo} 退款已原路退回，金额 ¥${amount}"},
            "SYSTEM_NOTICE", new String[]{"系统通知", "${content}"}
    );

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public NotificationService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public NotificationResponse send(NotificationRequest request, String idempotencyKey) {
        if (request == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "request body is required");
        }
        String userId = trim(request.getUserId());
        String template = trim(request.getTemplate());
        String channel = trim(request.getChannel());
        if (userId == null || template == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "userId and template are required");
        }
        if (userId.length() > 64 || template.length() > 64) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "userId or template exceeds 64 characters");
        }
        if (channel == null || channel.isBlank()) channel = DEFAULT_CHANNEL;
        if (!"IN_APP".equals(channel) && !"TEMPLATE_MSG".equals(channel)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid channel: " + channel);
        }
        Map<String, Object> params = request.getParams();
        String paramsJson;
        try {
            paramsJson = params == null || params.isEmpty() ? null : objectMapper.writeValueAsString(params);
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "params cannot be serialized");
        }
        if (paramsJson != null && paramsJson.length() > 2048) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "params must not exceed 2048 characters");
        }

        String key = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();
        if (key != null) {
            List<String> existing = jdbc.query(
                    "SELECT message_id FROM t_notification WHERE idempotency_key = ?",
                    (rs, n) -> rs.getString("message_id"), key);
            if (!existing.isEmpty()) {
                throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT, "Idempotency-Key already used");
            }
        }

        UserContext.CurrentUser current = UserContext.get();
        if (current != null && current.role() == Role.WAREHOUSE && !current.userId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "warehouse role can only notify its own userId");
        }

        String[] tpl = TEMPLATES.get(template);
        String title = tpl == null ? "消息通知" : tpl[0];
        String content = tpl == null ? "您有一条新的" + template + "通知" : tpl[1];
        if (params != null) {
            Object titleOverride = params.get("title");
            Object contentOverride = params.get("content");
            if (titleOverride != null) title = String.valueOf(titleOverride);
            if (contentOverride != null) content = String.valueOf(contentOverride);
            for (Map.Entry<String, Object> e : params.entrySet()) {
                if (e.getValue() != null) {
                    content = content.replace("${" + e.getKey() + "}", String.valueOf(e.getValue()));
                }
            }
        }
        title = trim(title);
        content = trim(content);
        if (title == null || title.isEmpty() || title.length() > 128
                || content == null || content.isEmpty() || content.length() > 255) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "rendered title/content length is invalid");
        }

        LocalDateTime now = LocalDateTime.now();
        String messageId = "MSG-" + now.format(MSG_ID_FMT) + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
        String status = "SENT";
        String operator = current == null ? "SYSTEM" : current.role() + ":" + current.userId();
        String operatorRole = current == null ? "SYSTEM" : current.role().name();
        String remark = "站内信推送 · " + template + " · " + messageId + " → " + userId;

        jdbc.update("INSERT INTO t_notification "
                        + "(id, message_id, user_id, channel, template, params_json, title, content, "
                        + "status, idempotency_key, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), messageId, userId, channel, template, paramsJson,
                title, content, status, key, java.sql.Timestamp.valueOf(now));

        jdbc.update("INSERT INTO t_op_log "
                        + "(id, order_no, from_status, to_status, operator, operator_role, action, remark, created_at) "
                        + "VALUES (?, NULL, NULL, NULL, ?, ?, 'NOTIFICATION', ?, ?)",
                BusinessNumber.nextId(), operator, operatorRole, remark, java.sql.Timestamp.valueOf(now));

        return new NotificationResponse(messageId, status, template, userId, channel,
                title, content, now.format(TS_FMT));
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
