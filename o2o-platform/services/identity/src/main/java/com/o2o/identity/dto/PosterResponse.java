package com.o2o.identity.dto;

/**
 * POST /api/v1/referral/poster 响应体
 */
public record PosterResponse(
        String posterUrl,
        String qrScene,
        int expireIn,
        String shareUrl
) {}
