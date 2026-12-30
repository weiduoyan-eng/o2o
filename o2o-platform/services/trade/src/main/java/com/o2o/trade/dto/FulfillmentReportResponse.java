package com.o2o.trade.dto;

/**
 * GET /api/v1/admin/reports/fulfillment · 履约报表响应。
 * 核心指标对齐文档与 mock：totalOrders / timeoutRate / voiceCallCount /
 * providerSwitchCount / avgAcceptSeconds；另附 timeoutOrderCount 与 acceptSampleCount
 * 便于解释超时率的分子与平均接单秒数的样本量。
 */
public record FulfillmentReportResponse(
        long totalOrders,
        double timeoutRate,
        int voiceCallCount,
        int providerSwitchCount,
        long avgAcceptSeconds,
        int timeoutOrderCount,
        int acceptSampleCount
) {}
