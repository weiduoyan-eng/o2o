package com.o2o.geo.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.WriteResult;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.geo.dto.FencePageResponse;
import com.o2o.geo.dto.FenceWriteRequest;
import com.o2o.geo.dto.FenceWriteResponse;
import com.o2o.geo.service.FenceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/v1/fences · 后台 HQ · 电子围栏查询、新建、编辑、逻辑删除
 */
@RestController
@Validated
@RequireRole(Role.HQ)
@RequestMapping("/api/v1/fences")
public class FenceController {

    private final FenceService fenceService;

    public FenceController(FenceService fenceService) {
        this.fenceService = fenceService;
    }

    @GetMapping
    public ApiResponse<FencePageResponse> list(
            @RequestParam(required = false) String warehouseId,
            @RequestParam(required = false) String district,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.ok(fenceService.list(warehouseId, district, page, pageSize));
    }

    @PostMapping
    public ApiResponse<WriteResult<FenceWriteResponse>> create(@Valid @RequestBody FenceWriteRequest request) {
        return ApiResponse.ok(new WriteResult<>(fenceService.create(request), "created"));
    }

    @PutMapping("/{id}")
    public ApiResponse<WriteResult<FenceWriteResponse>> update(@PathVariable String id,
                                                  @Valid @RequestBody FenceWriteRequest request) {
        return ApiResponse.ok(new WriteResult<>(fenceService.update(id, request), "updated"));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<java.util.Map<String,Object>> delete(@PathVariable String id) {
        fenceService.delete(id);
        return ApiResponse.ok(java.util.Map.of("id",id,"deleted",true));
    }
}
