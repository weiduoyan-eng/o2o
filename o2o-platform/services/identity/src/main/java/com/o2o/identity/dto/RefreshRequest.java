package com.o2o.identity.dto;

/**
 * POST /api/v1/auth/refresh 请求体。
 * 契约要求 refreshToken 必填，但 wx-login 未签发独立 refreshToken，
 * 因此实现上允许省略，缺省时以 Authorization Bearer 为准。
 */
public record RefreshRequest(String refreshToken) {}
