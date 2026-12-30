package com.o2o.catalog.dto;

import java.util.List;

/**
 * GET /api/v1/products/{id} 响应，对齐 ProductDetail schema（Product + 套装拆解 + 贺卡配置）。
 */
public record ProductDetailResponse(
        String spuId,
        String title,
        String price,
        String originalPrice,
        String coverUrl,
        String shelfCode,
        boolean isBundle,
        String stockStatus,
        List<BundleItem> bundleItems,
        boolean supportGreetingCard,
        int greetingCardLimit
) {
    public record BundleItem(String name, int qty, String imageUrl) {}
}
