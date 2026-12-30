package com.o2o.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * POST /api/v1/admin/products 请求体。
 */
public record ProductCreateRequest(
        String title,
        String subtitle,
        BigDecimal price,
        BigDecimal originalPrice,
        String shelfCode,
        String categoryId,
        List<String> images,
        String coverUrl,
        List<BundleItem> bundleItems,
        Boolean supportGreetingCard,
        Integer greetingCardLimit,
        Integer sortNo
) {
    public record BundleItem(String name, Integer qty, String imageUrl) {}
}
