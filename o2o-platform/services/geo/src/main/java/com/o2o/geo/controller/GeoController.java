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
    private final com.o2o.common.SandboxChannels channels;
    private final boolean fallback;

    public GeoController(GeoClient geoClient, com.o2o.common.SandboxChannels channels,
            @org.springframework.beans.factory.annotation.Value("${o2o.channels.map.fallback:false}") boolean fallback) {
        this.channels=channels;
        this.fallback=fallback;
        this.geoClient = geoClient;
    }

    @GetMapping("/reverse")
    public ApiResponse<GeoReverseResponse> reverse(
            @RequestParam @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal lng,
            @RequestParam @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal lat) {
        GeoClient.Result result;
        if (channels.enabled()) {
            try {
                var response=channels.call("map","reverse",java.util.UUID.randomUUID().toString(),
                        java.util.Map.of("lng",lng,"lat",lat));
                result=new GeoClient.Result(com.o2o.common.SandboxChannels.requireText(response,"district"),
                        com.o2o.common.SandboxChannels.requireText(response,"address"));
            } catch (com.o2o.common.BizException unavailable) {
                if (!fallback) throw unavailable;
                result=new GeoClient.Result("","定位解析暂不可用，请手动输入详细地址");
            }
        } else {
            result=geoClient.reverse(lng,lat);
        }
        return ApiResponse.ok(new GeoReverseResponse(
                result.district(), result.address(), new GeoReverseResponse.Location(lng, lat)));
    }
}
