package com.o2o.identity.dto;

/**
 * GET /api/v1/users/me 响应 data，对齐接口文档字段
 */
public record UserProfileResponse(
        String userId,
        String nickname,
        String openidMasked,
        String referrerId,
        String bindTime
) {}
