package com.o2o.identity.controller;

import com.o2o.common.ApiResponse;
import com.o2o.identity.dto.RefreshRequest;
import com.o2o.identity.dto.RefreshResponse;
import com.o2o.identity.dto.WxLoginRequest;
import com.o2o.identity.dto.WxLoginResponse;
import com.o2o.identity.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/auth/wx-login · C 端免鉴权
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/wx-login")
    public ApiResponse<WxLoginResponse> wxLogin(@Valid @RequestBody WxLoginRequest request) {
        return ApiResponse.ok(authService.login(request.code(), request.referrerId()));
    }

    @PostMapping("/refresh")
    public ApiResponse<RefreshResponse> refresh(
            @RequestHeader("Authorization") String authorization,
            @RequestBody(required = false) RefreshRequest request) {
        return ApiResponse.ok(authService.refresh(authorization, request == null ? null : request.refreshToken()));
    }
}
