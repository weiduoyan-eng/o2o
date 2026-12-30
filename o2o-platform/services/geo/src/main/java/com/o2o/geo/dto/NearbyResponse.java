package com.o2o.geo.dto;

import java.util.List;

/**
 * GET /api/v1/warehouses/nearby 响应，对齐 MockData.nearbyWarehouses 并补充营业时段状态。
 */
public record NearbyResponse(int total, List<WarehouseItem> list) {

    public record WarehouseItem(
            String warehouseId,
            String name,
            double distanceKm,
            String status,
            String businessHours,
            boolean isOpen,
            String address,
            String phone,
            String district,
            boolean available
    ) {}
}
