package com.o2o.catalog.controller;

import com.o2o.catalog.dto.BannerPosition;
import com.o2o.catalog.dto.BannerResponse;
import com.o2o.catalog.service.BannerService;
import com.o2o.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * GET /api/v1/banners · C 端 · 免鉴权 · 首屏焦点 Banner
 */
@RestController
public class BannerController {

    private final BannerService bannerService;

    public BannerController(BannerService bannerService) {
        this.bannerService = bannerService;
    }

    @GetMapping("/api/v1/banners")
    public ApiResponse<List<BannerResponse>> list(@RequestParam BannerPosition position) {
        return ApiResponse.ok(bannerService.list(position.name()));
    }
}
