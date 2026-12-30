package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.PayDataResponse;
import com.o2o.trade.dto.PayRequest;
import com.o2o.trade.service.PayService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/orders/{orderNo}/pay · C 端 · 需鉴权 · 发起支付
 */
@RestController
@RequestMapping("/api/v1/orders")
public class PayController {

    private final PayService payService;

    public PayController(PayService payService) {
        this.payService = payService;
    }

    @PostMapping("/{orderNo}/pay")
    public ApiResponse<PayDataResponse> pay(@PathVariable String orderNo,
                                            @RequestBody(required = false) PayRequest request) {
        return ApiResponse.ok(payService.pay(orderNo, request == null ? null : request.getChannel(),
                UserContext.userId()));
    }
}
