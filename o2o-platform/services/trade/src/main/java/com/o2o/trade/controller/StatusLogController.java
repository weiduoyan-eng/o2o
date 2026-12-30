package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.StatusLogResponse;
import com.o2o.trade.service.StatusLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/orders/{orderNo}/status-log · 后台 HQ · 订单状态机流转日志（审计）
 */
@RestController
@RequestMapping("/api/v1/orders")
public class StatusLogController {

    private final StatusLogService statusLogService;

    public StatusLogController(StatusLogService statusLogService) {
        this.statusLogService = statusLogService;
    }

    @GetMapping("/{orderNo}/status-log")
    @RequireRole(Role.HQ)
    public ApiResponse<StatusLogResponse> statusLog(@PathVariable String orderNo) {
        return ApiResponse.ok(statusLogService.query(orderNo));
    }
}
