package com.o2o.geo.dto;

import java.util.List;

/**
 * GET /api/v1/fences 响应，对齐 Fence schema。
 */
public record FencePageResponse(int total, List<FenceItem> list) {

    public record FenceItem(
            String id,
            String warehouseId,
            String district,
            List<List<Double>> polygon,
            boolean enabled,
            int version
    ) {}
}
