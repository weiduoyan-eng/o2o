package com.o2o.geo.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * POST /api/v1/admin/warehouses 请求体，对齐 openapi.yaml WarehouseCreate schema。
 */
public record WarehouseCreateRequest(
        @NotBlank(message = "name is required") @Size(max = 100) String name,
        @NotBlank(message = "ownerId is required") @Size(max = 64) String ownerId,
        @NotNull(message = "lng is required") @DecimalMin("-180") @DecimalMax("180") BigDecimal lng,
        @NotNull(message = "lat is required") @DecimalMin("-90") @DecimalMax("90") BigDecimal lat,
        @Size(max = 64) String businessHours,
        @Min(100) @Max(50000) Integer radius,
        @Size(max = 32) String phone,
        @Size(max = 255) String address
) {}
