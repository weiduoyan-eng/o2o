package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.AuditLogPageResponse;
import com.o2o.trade.service.AdminAuditLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/admin/audit-logs · 后台 · 操作审计日志
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminAuditLogController {

    private final AdminAuditLogService auditLogService;

    public AdminAuditLogController(AdminAuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping("/audit-logs")
    @RequireRole({Role.HQ, Role.WAREHOUSE})
    public ApiResponse<AuditLogPageResponse> auditLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String orderNo) {
        return ApiResponse.ok(auditLogService.list(page, pageSize, orderNo));
    }
}
