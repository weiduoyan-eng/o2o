package com.o2o.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * PUT /api/v1/admin/products/{id} 请求体（部分字段更新 + 上下架）。
 * 字段为 null 表示不修改；bundleItems 传空数组表示解除套装标记。
 */
public record ProductUpdateRequest(
        String title,
        String subtitle,
        BigDecimal price,
        BigDecimal originalPrice,
        String shelfCode,
        String categoryId,
        List<String> images,
        String coverUrl,
        List<ProductCreateRequest.BundleItem> bundleItems,
        Boolean supportGreetingCard,
        Integer greetingCardLimit,
        Integer sortNo,
        String status,
        StockAdjustment stock
) {
    public record StockAdjustment(Long warehouseId, String skuId, Integer delta, Integer expectedVersion) {}
}
