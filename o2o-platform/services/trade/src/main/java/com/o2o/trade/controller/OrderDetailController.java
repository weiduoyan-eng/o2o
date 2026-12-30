package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.OrderDetailResponse;
import com.o2o.trade.service.OrderDetailService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/orders/{orderNo} · C 端 · 需鉴权 · 订单详情
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderDetailController {

    private final OrderDetailService orderDetailService;

    public OrderDetailController(OrderDetailService orderDetailService) {
        this.orderDetailService = orderDetailService;
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<OrderDetailResponse> detail(@PathVariable String orderNo) {
        return ApiResponse.ok(orderDetailService.detail(orderNo, UserContext.userId()));
    }
}
