package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.ConfirmReceiptResponse;
import com.o2o.trade.service.ConfirmReceiptService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/orders/{orderNo}/confirm-receipt · C 端 / 骑手 · 需鉴权 · 确认签收并触发清分记账
 */
@RestController
@RequestMapping("/api/v1/orders")
public class ConfirmReceiptController {

    private final ConfirmReceiptService confirmReceiptService;

    public ConfirmReceiptController(ConfirmReceiptService confirmReceiptService) {
        this.confirmReceiptService = confirmReceiptService;
    }

    @PostMapping("/{orderNo}/confirm-receipt")
    @RequireRole({Role.CONSUMER, Role.RIDER})
    public ApiResponse<ConfirmReceiptResponse> confirm(@PathVariable String orderNo) {
        return ApiResponse.ok(confirmReceiptService.confirm(orderNo));
    }
}
