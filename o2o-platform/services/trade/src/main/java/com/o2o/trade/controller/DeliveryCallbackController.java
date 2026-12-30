package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.trade.dto.DeliveryCallbackRequest;
import com.o2o.trade.service.DeliveryCallbackService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/callbacks/delivery · 跑腿平台配送状态与轨迹回调 · 免鉴权（验签）。
 * 仅业务已应用或相同事件重放时返回成功。
 */
@RestController
@RequestMapping("/api/v1/callbacks")
public class DeliveryCallbackController {

    private final DeliveryCallbackService deliveryCallbackService;

    public DeliveryCallbackController(DeliveryCallbackService deliveryCallbackService) {
        this.deliveryCallbackService = deliveryCallbackService;
    }

    @PostMapping("/delivery")
    public ApiResponse<java.util.Map<String,Object>> delivery(
            @RequestHeader(value = "X-Sign", required = false) String sign,
            @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
            @RequestBody(required = false) DeliveryCallbackRequest request) {
        deliveryCallbackService.handle(sign, timestamp, request);
        return ApiResponse.ok(java.util.Map.of("received",true,"status",request.getStatus()));
    }
}
