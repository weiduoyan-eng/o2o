package com.o2o.geo.controller;

import com.o2o.common.ApiResponse;
import com.o2o.geo.dto.NearbyResponse;
import com.o2o.geo.dto.RouteResponse;
import com.o2o.geo.service.NearbyWarehouseService;
import com.o2o.geo.service.WarehouseRouteService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * GET /api/v1/warehouses/route & /nearby · C 端需鉴权
 */
@RestController
@Validated
@RequestMapping("/api/v1/warehouses")
public class WarehouseController {

    private final WarehouseRouteService routeService;
    private final NearbyWarehouseService nearbyService;

    public WarehouseController(WarehouseRouteService routeService, NearbyWarehouseService nearbyService) {
        this.routeService = routeService;
        this.nearbyService = nearbyService;
    }

    @GetMapping("/route")
    public ApiResponse<RouteResponse> route(
            @RequestParam @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal lng,
            @RequestParam @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal lat,
            @RequestParam(required = false) String skuIds) {
        return ApiResponse.ok(routeService.route(lng, lat, skuIds));
    }

    @GetMapping("/nearby")
    public ApiResponse<NearbyResponse> nearby(
            @RequestParam @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal lng,
            @RequestParam @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal lat,
            @RequestParam(defaultValue = "3000") @Min(100) @Max(50000) int radius) {
        return ApiResponse.ok(nearbyService.nearby(lng, lat, radius));
    }
}
