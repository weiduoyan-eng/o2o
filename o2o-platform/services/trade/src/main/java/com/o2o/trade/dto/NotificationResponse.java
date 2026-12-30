package com.o2o.trade.dto;

/**
 * POST /api/v1/notifications · 站内信 / 模板消息推送响应。
 */
public record NotificationResponse(
        String messageId,
        String status,
        String template,
        String userId,
        String channel,
        String title,
        String content,
        String sentAt
) {}
