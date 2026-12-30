package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.IdempotencyFilter;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.RefundRequest;
import com.o2o.trade.dto.RefundResponse;
import com.o2o.trade.service.RefundService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/orders/{orderNo}/refund · C 端 · 需鉴权 · 申请退款（含售后仲裁）
 */
@RestController
@RequestMapping("/api/v1/orders")
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    @PostMapping("/{orderNo}/refund")
    public ApiResponse<RefundResponse> refund(
            @PathVariable String orderNo,
            @RequestHeader(value = IdempotencyFilter.HEADER, required = false) String idempotencyKey,
            @RequestBody(required = false) RefundRequest request) {
        return ApiResponse.ok(refundService.apply(orderNo, request, IdempotencyFilter.scopedKey(idempotencyKey, orderNo), UserContext.userId()));
    }
}
