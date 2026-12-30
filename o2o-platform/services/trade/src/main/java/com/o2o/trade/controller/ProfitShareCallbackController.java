package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.trade.dto.ProfitShareCallbackRequest;
import com.o2o.trade.service.ProfitShareCallbackService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v2/callbacks/profit-share · V2 分账 / 回退结果回调 · 免鉴权（验签）。
 * 仅业务已应用或相同事件重放时返回成功。
 */
@RestController
@RequestMapping("/api/v2/callbacks")
public class ProfitShareCallbackController {

    private final ProfitShareCallbackService profitShareCallbackService;

    public ProfitShareCallbackController(ProfitShareCallbackService profitShareCallbackService) {
        this.profitShareCallbackService = profitShareCallbackService;
    }

    @PostMapping("/profit-share")
    public ApiResponse<java.util.Map<String,Object>> profitShare(
            @RequestHeader(value = "X-Sign", required = false) String sign,
            @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
            @RequestBody(required = false) ProfitShareCallbackRequest request) {
        profitShareCallbackService.handle(sign, timestamp, request);
        return ApiResponse.ok(java.util.Map.of("received",true,"shareStatus",request.getResult()));
    }
}
