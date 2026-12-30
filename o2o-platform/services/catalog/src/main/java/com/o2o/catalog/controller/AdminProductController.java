package com.o2o.catalog.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.WriteResult;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.catalog.dto.AdminProductPageResponse;
import com.o2o.catalog.dto.ProductCreateRequest;
import com.o2o.catalog.dto.ProductUpdateRequest;
import com.o2o.catalog.service.AdminProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/v1/admin/products · 后台商品库列表与新增（HQ / WAREHOUSE）
 */
@RestController
@Validated
@RequireRole({Role.HQ, Role.WAREHOUSE})
@RequestMapping("/api/v1/admin/products")
public class AdminProductController {

    private final AdminProductService service;

    public AdminProductController(AdminProductService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<AdminProductPageResponse> list(
            @RequestParam(required = false) String spuId,
            @RequestParam(required = false) String shelfCode,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.ok(service.list(spuId, shelfCode, status, page, pageSize));
    }

    @PostMapping
    @RequireRole({Role.HQ})
    public ApiResponse<WriteResult<AdminProductPageResponse.ProductItem>> create(
            @Valid @RequestBody ProductCreateRequest request) {
        return ApiResponse.ok(new WriteResult<>(service.create(request), "created"));
    }

    @PutMapping("/{id}")
    @RequireRole({Role.HQ})
    public ApiResponse<WriteResult<AdminProductPageResponse.ProductItem>> update(
            @PathVariable String id, @Valid @RequestBody ProductUpdateRequest request) {
        return ApiResponse.ok(new WriteResult<>(service.update(id, request), java.util.Map.of("updated",true,"historySnapshotPreserved",true)));
    }
}
