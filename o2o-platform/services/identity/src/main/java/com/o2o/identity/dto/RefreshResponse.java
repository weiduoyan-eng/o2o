package com.o2o.identity.dto;

/**
 * POST /api/v1/auth/refresh 响应 data
 */
public record RefreshResponse(
        String token,
        long expiresIn,
        String userId
) {}
