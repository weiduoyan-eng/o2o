package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.trade.dto.RefundCallbackRequest;
import com.o2o.trade.service.RefundCallbackService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/callbacks/refund · 三方退款 · 免鉴权（验签）
 * 退款结果通知，更新退款单状态；V2 按订单快照比例触发分账回退。
 * 仅业务已应用或相同事件重放时返回成功。
 */
@RestController
@RequestMapping("/api/v1/callbacks")
public class RefundCallbackController {

    private final RefundCallbackService refundCallbackService;

    public RefundCallbackController(RefundCallbackService refundCallbackService) {
        this.refundCallbackService = refundCallbackService;
    }

    @PostMapping("/refund")
    public ApiResponse<java.util.Map<String,Object>> refund(
            @RequestHeader(value = "X-Sign", required = false) String sign,
            @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
            @RequestBody(required = false) RefundCallbackRequest request) {
        refundCallbackService.handle(sign, timestamp, request);
        return ApiResponse.ok(java.util.Map.of("received",true,"orderStatus", refundCallbackService.orderStatus(request.getOrderNo())));
    }
}
