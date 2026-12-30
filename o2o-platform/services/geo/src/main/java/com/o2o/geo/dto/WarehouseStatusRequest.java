package com.o2o.geo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * PUT /api/v1/admin/warehouses/{id}/status 请求体。
 */
public record WarehouseStatusRequest(@NotBlank(message = "status is required") String status) {}
