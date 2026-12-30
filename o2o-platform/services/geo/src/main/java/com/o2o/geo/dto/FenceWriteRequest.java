package com.o2o.geo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * POST /api/v1/fences、PUT /api/v1/fences/{id} 请求体，对齐 FenceCreate schema。
 *
 * @param version 可选，PUT 时用于乐观锁校验；不匹配返回 40901
 */
public record FenceWriteRequest(
        @NotBlank(message = "warehouseId is required") String warehouseId,
        @NotBlank(message = "district is required") String district,
        @NotNull(message = "polygon is required")
        @Size(min = 3, message = "polygon requires at least 3 points") List<List<Double>> polygon,
        Boolean enabled,
        Integer version
) {}
