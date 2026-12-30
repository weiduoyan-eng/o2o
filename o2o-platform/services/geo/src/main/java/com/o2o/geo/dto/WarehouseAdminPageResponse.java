package com.o2o.geo.dto;

import java.util.List;

/**
 * GET /api/v1/admin/warehouses 响应。
 */
public record WarehouseAdminPageResponse(int total, List<WarehouseItem> list) {

    public record WarehouseItem(
            String id,
            String name,
            String ownerId,
            String status,
            String auditResult,
            double lng,
            double lat,
            int radius,
            String businessHours,
            String phone,
            String address,
            String district,
            List<String> districts
    ) {}
}
