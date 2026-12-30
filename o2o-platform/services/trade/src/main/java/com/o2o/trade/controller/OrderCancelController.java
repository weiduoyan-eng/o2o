package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.CancelOrderRequest;
import com.o2o.trade.dto.CancelOrderResponse;
import com.o2o.trade.service.OrderCancelService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/orders/{orderNo}/cancel · C 端 · 需鉴权 · 取消订单并原子释放库存
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderCancelController {

    private final OrderCancelService orderCancelService;

    public OrderCancelController(OrderCancelService orderCancelService) {
        this.orderCancelService = orderCancelService;
    }

    @PostMapping("/{orderNo}/cancel")
    public ApiResponse<CancelOrderResponse> cancel(@PathVariable String orderNo,
                                                   @RequestBody(required = false) CancelOrderRequest request) {
        return ApiResponse.ok(orderCancelService.cancel(orderNo,
                request == null ? null : request.getReason(), UserContext.userId()));
    }
}
