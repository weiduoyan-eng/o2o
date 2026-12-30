package com.o2o.trade.dto;

/**
 * POST /api/v1/admin/orders/{orderNo}/intervene 响应 data
 */
public record AdminOrderInterveneResponse(
        String orderNo,
        String action,
        String beforeStatus,
        String afterStatus,
        boolean executed,
        String remark,
        String refundNo,
        String deliveryNo,
        String provider,
        boolean releasedStock,
        int processedReviewCount) {
}
