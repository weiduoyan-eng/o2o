package com.o2o.identity.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.UserContext;
import com.o2o.identity.dto.PosterRequest;
import com.o2o.identity.dto.PosterResponse;
import com.o2o.identity.dto.ReferralBindRequest;
import com.o2o.identity.dto.ReferralBindResponse;
import com.o2o.identity.service.AuthService;
import com.o2o.identity.service.PosterService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 归因与推广：绑定 / 分享海报 · C 端需鉴权
 */
@RestController
@RequestMapping("/api/v1/referral")
public class ReferralController {

    private final AuthService authService;
    private final PosterService posterService;

    public ReferralController(AuthService authService, PosterService posterService) {
        this.authService = authService;
        this.posterService = posterService;
    }

    @PostMapping("/bind")
    public ApiResponse<ReferralBindResponse> bind(@Valid @RequestBody ReferralBindRequest request) {
        return ApiResponse.ok(authService.bindReferral(
                UserContext.userId(), request.referrerId(), request.source()));
    }

    @PostMapping("/poster")
    public ApiResponse<PosterResponse> poster(@Valid @RequestBody PosterRequest request) {
        return ApiResponse.ok(posterService.generate(
                UserContext.userId(), request.scene(), request.productId()));
    }
}
