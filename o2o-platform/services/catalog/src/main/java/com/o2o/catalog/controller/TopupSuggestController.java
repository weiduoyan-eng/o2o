package com.o2o.catalog.controller;

import com.o2o.catalog.dto.TopupSuggestRequest;
import com.o2o.catalog.dto.TopupSuggestResponse;
import com.o2o.catalog.service.TopupSuggestService;
import com.o2o.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/cart/topup-suggest · C 端 · 需鉴权 · 满 29 免配送费智能凑单
 */
@RestController
@RequestMapping("/api/v1/cart")
public class TopupSuggestController {

    private final TopupSuggestService topupSuggestService;

    public TopupSuggestController(TopupSuggestService topupSuggestService) {
        this.topupSuggestService = topupSuggestService;
    }

    @PostMapping("/topup-suggest")
    public ApiResponse<TopupSuggestResponse> suggest(@Valid @RequestBody TopupSuggestRequest request) {
        return ApiResponse.ok(topupSuggestService.suggest(request));
    }
}
