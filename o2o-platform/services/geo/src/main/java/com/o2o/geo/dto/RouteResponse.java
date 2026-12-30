package com.o2o.geo.dto;

import java.util.List;

/**
 * GET /api/v1/warehouses/route 响应体
 */
public record RouteResponse(
        String warehouseId,
        String warehouseName,
        double distanceKm,
        int etaMinutes,
        String etaText,
        List<String> supportedSkus,
        String deliveryFee,
        String freeDeliveryThreshold
) {}
