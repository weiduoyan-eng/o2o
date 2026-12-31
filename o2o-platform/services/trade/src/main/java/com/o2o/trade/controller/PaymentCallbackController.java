package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.trade.dto.PaymentCallbackRequest;
import com.o2o.trade.service.PaymentCallbackService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/callbacks/payment · 三方支付 · 免鉴权（验签）
 * 仅业务已应用或相同事件重放时返回成功。
 */
@RestController
@RequestMapping("/api/v1/callbacks")
public class PaymentCallbackController {

    private final PaymentCallbackService paymentCallbackService;

    public PaymentCallbackController(PaymentCallbackService paymentCallbackService) {
        this.paymentCallbackService = paymentCallbackService;
    }

    @PostMapping("/payment")
    public ApiResponse<java.util.Map<String,Object>> payment(
            @RequestHeader(value = "X-Sign", required = false) String sign,
            @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
            @RequestBody(required = false) PaymentCallbackRequest request) {
        paymentCallbackService.handle(sign, timestamp, request);
        boolean paid = "SUCCESS".equals(request.getResult());
        return ApiResponse.ok(java.util.Map.of("received",true,"orderStatus", paid ? "WAIT_ACCEPT" : "PENDING_PAY", "deliveryCreated", paid && paymentCallbackService.deliveryCreated(request.getPayNo())));
    }
}
