package com.o2o.identity.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.UserContext;
import com.o2o.identity.dto.UserProfileResponse;
import com.o2o.identity.service.AuthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/users/me · C 端需鉴权
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    public ApiResponse<UserProfileResponse> me() {
        return ApiResponse.ok(authService.profile(UserContext.userId()));
    }
}
