package com.o2o.geo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * PUT /api/v1/admin/warehouses/{id}/audit 请求体。
 */
public record WarehouseAuditRequest(
        @NotBlank(message = "auditResult is required") String auditResult,
        @Size(max = 255) String remark
) {}
