package com.o2o.geo.dto;

import java.util.List;

/**
 * 围栏写操作响应，返回落库后的围栏快照（含自增版本）。
 */
public record FenceWriteResponse(
        String id,
        String warehouseId,
        String district,
        List<List<Double>> polygon,
        boolean enabled,
        int version
) {}
