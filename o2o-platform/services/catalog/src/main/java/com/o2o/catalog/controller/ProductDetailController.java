package com.o2o.catalog.controller;

import com.o2o.catalog.dto.ProductDetailResponse;
import com.o2o.catalog.service.ProductDetailService;
import com.o2o.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/products/{id} · C 端 · 免鉴权 · 商品详情（含套装内容物拆解）
 */
@RestController
@RequestMapping("/api/v1/products")
public class ProductDetailController {

    private final ProductDetailService productDetailService;

    public ProductDetailController(ProductDetailService productDetailService) {
        this.productDetailService = productDetailService;
    }

    @GetMapping("/{id}")
    public ApiResponse<ProductDetailResponse> detail(@PathVariable String id) {
        return ApiResponse.ok(productDetailService.detail(id));
    }
}
