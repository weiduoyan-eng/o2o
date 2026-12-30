package com.o2o.catalog.dto;

import java.util.List;

/**
 * GET /api/v1/admin/products 响应。
 */
public record AdminProductPageResponse(int total, List<ProductItem> list) {

    public record ProductItem(
            String id,
            String spuId,
            String title,
            String subtitle,
            String price,
            String originalPrice,
            String coverUrl,
            String shelfCode,
            String categoryId,
            boolean isBundle,
            List<ProductDetailResponse.BundleItem> bundleItems,
            boolean supportGreetingCard,
            int greetingCardLimit,
            String status,
            int sortNo,
            String stockStatus, List<String> skuIds
    ) {}
}
