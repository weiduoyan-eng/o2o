package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.OrderListResponse;
import com.o2o.trade.service.OrderListService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/orders · C 端 · 需鉴权 · 当前用户订单列表
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderListController {

    private final OrderListService orderListService;

    public OrderListController(OrderListService orderListService) {
        this.orderListService = orderListService;
    }

    @GetMapping
    public ApiResponse<OrderListResponse> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(orderListService.list(UserContext.userId(), status, page, pageSize));
    }
}
