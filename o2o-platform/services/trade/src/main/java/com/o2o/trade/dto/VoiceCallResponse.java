package com.o2o.trade.dto;

/**
 * POST /api/v1/voice-calls · 语音外呼响应，字段对齐文档与 mock。
 */
public record VoiceCallResponse(
        String id,
        String phone,
        String warehouseId,
        String orderNo,
        String status,
        String template,
        String callAt,
        int durationSeconds,
        String callResult,
        String deliveryNo
) {}
