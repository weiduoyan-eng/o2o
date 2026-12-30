package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.DashboardOverviewResponse;
import com.o2o.trade.service.AdminDashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/admin/dashboard/overview · 后台 HQ · 数据看板总览（V2）
 */
@RestController
@RequestMapping("/api/v1/admin/dashboard")
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    public AdminDashboardController(AdminDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    @RequireRole(Role.HQ)
    public ApiResponse<DashboardOverviewResponse> overview(
            @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(dashboardService.overview(days));
    }
}
