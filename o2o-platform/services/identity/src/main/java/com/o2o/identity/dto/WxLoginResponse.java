package com.o2o.identity.dto;

/**
 * POST /api/v1/auth/wx-login 响应 data，对齐接口文档字段
 */
public record WxLoginResponse(
        String token,
        long expiresIn,
        String userId,
        boolean isNewUser
) {}
