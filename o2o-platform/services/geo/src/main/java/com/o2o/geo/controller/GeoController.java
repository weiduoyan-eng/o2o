package com.o2o.geo.controller;

import com.o2o.common.ApiResponse;
import com.o2o.geo.adapter.GeoClient;
import com.o2o.geo.dto.GeoReverseResponse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * GET /api/v1/geo/reverse · C 端需鉴权 · GCJ-02 坐标
 */
@RestController
@Validated
@RequestMapping("/api/v1/geo")
public class GeoController {

    private final GeoClient geoClient;

    public GeoController(GeoClient geoClient) {
        this.geoClient = geoClient;
    }

    @GetMapping("/reverse")
    public ApiResponse<GeoReverseResponse> reverse(
            @RequestParam @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal lng,
            @RequestParam @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal lat) {
        GeoClient.Result result = geoClient.reverse(lng, lat);
        return ApiResponse.ok(new GeoReverseResponse(
                result.district(), result.address(), new GeoReverseResponse.Location(lng, lat)));
    }
}
