package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.FulfillmentReportResponse;
import com.o2o.trade.service.AdminFulfillmentReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/admin/reports/fulfillment · 后台 HQ · 履约报表（超时率 / 外呼次数 / 运力切换）
 */
@RestController
@RequestMapping("/api/v1/admin/reports")
public class AdminFulfillmentReportController {

    private final AdminFulfillmentReportService reportService;

    public AdminFulfillmentReportController(AdminFulfillmentReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/fulfillment")
    @RequireRole(Role.HQ)
    public ApiResponse<FulfillmentReportResponse> fulfillment() {
        return ApiResponse.ok(reportService.report());
    }
}
