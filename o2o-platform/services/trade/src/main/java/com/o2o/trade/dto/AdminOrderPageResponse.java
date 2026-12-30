package com.o2o.trade.dto;

import java.util.List;
import java.util.Map;

/**
 * GET /api/v1/admin/orders 响应 data：订单监控列表（含异常标记与状态分布）
 */
public record AdminOrderPageResponse(
        long total,
        int exceptionCount,
        Map<String, Integer> byStatus,
        List<AdminOrderItem> list) {

    public record AdminOrderItem(
            String orderNo,
            String status,
            String statusText,
            String amount,
            String deliveryFee,
            String discount,
            String payAmount,
            String payExpireAt,
            String snapshotId,
            SplitRatio splitRatio,
            String userId,
            String warehouseId,
            String warehouseName,
            String createdAt,
            String paidAt,
            String completedAt,
            String receiver,
            String phoneMasked,
            int skuCount,
            int itemQty,
            String deliveryNo,
            String deliveryStatus,
            String provider,
            String refundNo,
            String refundStatus,
            int pendingReviewCount,
            boolean exception,
            String exceptionReason) {
    }
}
