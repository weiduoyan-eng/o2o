package com.o2o.catalog.dto;

/**
 * GET /api/v1/banners 响应项，对齐 Banner schema。
 */
public record BannerResponse(
        String id,
        String imageUrl,
        String link,
        String title
) {}
