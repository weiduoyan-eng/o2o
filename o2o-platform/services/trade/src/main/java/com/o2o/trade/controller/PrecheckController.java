package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.trade.dto.PrecheckRequest;
import com.o2o.trade.dto.PrecheckResponse;
import com.o2o.trade.service.PrecheckService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/orders/precheck · C 端 · 需鉴权 · 下单预校验（不锁库存）
 */
@RestController
@RequestMapping("/api/v1/orders")
public class PrecheckController {

    private final PrecheckService precheckService;

    public PrecheckController(PrecheckService precheckService) {
        this.precheckService = precheckService;
    }

    @PostMapping("/precheck")
    public ApiResponse<PrecheckResponse> precheck(@RequestBody(required = false) PrecheckRequest request) {
        return ApiResponse.ok(precheckService.precheck(request));
    }
}
