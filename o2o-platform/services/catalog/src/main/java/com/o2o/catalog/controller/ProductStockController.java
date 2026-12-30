package com.o2o.catalog.controller;

import com.o2o.catalog.dto.ProductStockResponse;
import com.o2o.catalog.service.ProductStockService;
import com.o2o.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/products/{id}/stock · C 端 · 需鉴权 · 指定仓库实时可售库存
 */
@RestController
@RequestMapping("/api/v1/products")
public class ProductStockController {

    private final ProductStockService productStockService;

    public ProductStockController(ProductStockService productStockService) {
        this.productStockService = productStockService;
    }

    @GetMapping("/{id}/stock")
    public ApiResponse<ProductStockResponse> stock(@PathVariable String id,
                                                   @RequestParam String warehouseId) {
        return ApiResponse.ok(productStockService.stock(id, warehouseId));
    }
}
