package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.IdempotencyFilter;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.OrderCreateRequest;
import com.o2o.trade.dto.OrderData;
import com.o2o.trade.service.OrderCreateService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/orders · C 端 · 需鉴权 · Idempotency-Key 必填
 * 幂等命中返回 40903 及已创建订单快照
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderCreateController {

    private final OrderCreateService orderCreateService;

    public OrderCreateController(OrderCreateService orderCreateService) {
        this.orderCreateService = orderCreateService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OrderData>> create(
            @RequestHeader(value = IdempotencyFilter.HEADER, required = false) String idempotencyKey,
            @RequestBody(required = false) OrderCreateRequest request) {
        OrderCreateService.OrderCreateOutcome outcome = orderCreateService.create(
                request, IdempotencyFilter.scopedKey(idempotencyKey, "orders"), UserContext.userId());
        return ResponseEntity.ok(ApiResponse.ok(outcome.data()));
    }
}
