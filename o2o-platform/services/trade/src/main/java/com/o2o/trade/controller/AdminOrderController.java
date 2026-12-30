package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.AdminOrderPageResponse;
import com.o2o.trade.service.AdminOrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/admin/orders · 后台管理 · 订单监控列表（HQ / WAREHOUSE）
 */
@RestController
@RequestMapping("/api/v1/admin/orders")
public class AdminOrderController {

    private final AdminOrderService adminOrderService;

    public AdminOrderController(AdminOrderService adminOrderService) {
        this.adminOrderService = adminOrderService;
    }

    @GetMapping
    @RequireRole({Role.HQ, Role.WAREHOUSE})
    public ApiResponse<AdminOrderPageResponse> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String warehouseId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(required = false) Boolean exceptionOnly) {
        return ApiResponse.ok(adminOrderService.list(page, pageSize, status, warehouseId,
                startTime, endTime, exceptionOnly));
    }
}
