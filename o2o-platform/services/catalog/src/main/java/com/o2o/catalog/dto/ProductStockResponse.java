package com.o2o.catalog.dto;

/**
 * GET /api/v1/products/{id}/stock 响应，对齐接口文档 { warehouseId, available, locked } 并附 skuId。
 */
public record ProductStockResponse(
        String warehouseId,
        String skuId,
        int available,
        int locked,
        Integer version
) {}
