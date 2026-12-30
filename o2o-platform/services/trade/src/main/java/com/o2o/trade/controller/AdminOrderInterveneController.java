package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.AdminOrderInterveneRequest;
import com.o2o.trade.dto.AdminOrderInterveneResponse;
import com.o2o.trade.service.AdminOrderInterveneService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/admin/orders/{orderNo}/intervene · 后台管理 · 异常订单人工干预（HQ / WAREHOUSE）
 */
@RestController
@RequestMapping("/api/v1/admin/orders")
public class AdminOrderInterveneController {

    private final AdminOrderInterveneService interveneService;

    public AdminOrderInterveneController(AdminOrderInterveneService interveneService) {
        this.interveneService = interveneService;
    }

    @PostMapping("/{orderNo}/intervene")
    @RequireRole({Role.HQ, Role.WAREHOUSE})
    public ApiResponse<AdminOrderInterveneResponse> intervene(
            @PathVariable String orderNo,
            @RequestBody(required = false) AdminOrderInterveneRequest request) {
        return ApiResponse.ok(interveneService.intervene(orderNo, request));
    }
}
