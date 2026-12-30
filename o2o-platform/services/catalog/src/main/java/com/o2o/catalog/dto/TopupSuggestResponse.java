package com.o2o.catalog.dto;

import java.util.List;

/**
 * POST /api/v1/cart/topup-suggest 响应，对齐 openapi.yaml。
 */
public record TopupSuggestResponse(
        String currentAmount,
        String threshold,
        String gapAmount,
        boolean freeDelivery,
        List<ProductListResponse.ProductItem> suggestions
) {}
