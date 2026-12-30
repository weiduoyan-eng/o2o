package com.o2o.geo.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.WriteResult;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.geo.dto.WarehouseAdminPageResponse;
import com.o2o.geo.dto.WarehouseAuditRequest;
import com.o2o.geo.dto.WarehouseCreateRequest;
import com.o2o.geo.dto.WarehouseStatusRequest;
import com.o2o.geo.service.AdminWarehouseService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/v1/admin/warehouses · 后台仓库列表、新建与入驻审核（HQ）
 */
@RestController
@Validated
@RequireRole(Role.HQ)
@RequestMapping("/api/v1/admin/warehouses")
public class AdminWarehouseController {

    private final AdminWarehouseService service;

    public AdminWarehouseController(AdminWarehouseService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<WarehouseAdminPageResponse> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String district,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.ok(service.list(status, district, page, pageSize));
    }

    @PostMapping
    public ApiResponse<WriteResult<WarehouseAdminPageResponse.WarehouseItem>> create(
            @Valid @RequestBody WarehouseCreateRequest request) {
        return ApiResponse.ok(new WriteResult<>(service.create(request), "created"));
    }

    @PutMapping("/{id}/audit")
    public ApiResponse<WriteResult<WarehouseAdminPageResponse.WarehouseItem>> audit(
            @PathVariable String id, @Valid @RequestBody WarehouseAuditRequest request) {
        return ApiResponse.ok(new WriteResult<>(service.audit(id, request), "audited"));
    }

    @PutMapping("/{id}/status")
    @RequireRole({Role.HQ, Role.WAREHOUSE})
    public ApiResponse<WriteResult<WarehouseAdminPageResponse.WarehouseItem>> updateStatus(
            @PathVariable String id, @Valid @RequestBody WarehouseStatusRequest request) {
        return ApiResponse.ok(new WriteResult<>(service.updateStatus(id, request), "updated"));
    }
}
