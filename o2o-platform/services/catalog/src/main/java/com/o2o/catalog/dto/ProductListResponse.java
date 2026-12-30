package com.o2o.catalog.dto;

import java.util.List;

/**
 * GET /api/v1/products 响应，对齐 { total, list } 结构。
 */
public record ProductListResponse(int total, List<ProductItem> list) {

    public record ProductItem(
            String spuId,
            String title,
            String price,
            String originalPrice,
            String coverUrl,
            String shelfCode,
            boolean isBundle,
            String stockStatus
    ) {}
}
