package com.o2o.mock.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.mock.MockData;
import com.o2o.mock.Scenario;
import com.o2o.mock.ScenarioHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 位置与选仓：逆地址、动态选仓、附近仓库、电子围栏 CRUD
 */
@RestController
@RequestMapping("/api/v1")
public class GeoController {

    private final MockData data;
    private final ScenarioHelper scenario;

    public GeoController(MockData data, ScenarioHelper scenario) {
        this.data = data;
        this.scenario = scenario;
    }

    @GetMapping("/geo/reverse")
    public ApiResponse<Map<String, Object>> reverse(@RequestParam(required = false) Double lng,
                                                     @RequestParam(required = false) Double lat,
                                                     HttpServletRequest request) {
        scenario.check(request, Scenario.BIZ_ERROR, Scenario.TIMEOUT, Scenario.UNAVAILABLE);
        requireLocation(lng, lat);
        return ApiResponse.ok(data.example("getV1GeoReverse","location",Map.of("lng",lng,"lat",lat)));
    }

    @GetMapping("/warehouses/route")
    public ApiResponse<Map<String, Object>> route(@RequestParam(required = false) Double lng,
                                                   @RequestParam(required = false) Double lat,
                                                   @RequestParam(required = false) String skuIds,
                                                   HttpServletRequest request) {
        scenario.check(request, Scenario.NO_AVAILABLE_WAREHOUSE, Scenario.TIMEOUT, Scenario.BIZ_ERROR);
        requireLocation(lng, lat);
        if (skuIds == null || skuIds.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "skuIds is required");
        }
        return ApiResponse.ok(data.routeData());
    }

    @GetMapping("/warehouses/nearby")
    public ApiResponse<Map<String, Object>> nearby(@RequestParam(required = false) Double lng,
                                                    @RequestParam(required = false) Double lat,
                                                    @RequestParam(defaultValue = "3000") Integer radius) {
        requireLocation(lng, lat);
        return ApiResponse.ok(data.example("getV1WarehousesNearby"));
    }

    @GetMapping("/fences")
    public ApiResponse<Map<String, Object>> fences(@RequestParam(defaultValue = "1") Integer page,
                                                    @RequestParam(defaultValue = "20") Integer pageSize,
                                                    @RequestParam(required = false) String warehouseId,
                                                    @RequestParam(required = false) String district) {
        return ApiResponse.ok(data.fences());
    }

    @PostMapping("/fences")
    public ApiResponse<Map<String, Object>> createFence(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> result = data.writeExample("postV1Fences",body);
        result.put("id", "2004");
        result.put("created", true);
        result.put("warehouseId", body == null ? null : body.get("warehouseId"));
        return ApiResponse.ok(result);
    }

    @PutMapping("/fences/{id}")
    public ApiResponse<Map<String, Object>> updateFence(@PathVariable String id,
                                                         @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(data.writeExample("putV1FencesId",body,"id",id,"version",2));
    }

    @DeleteMapping("/fences/{id}")
    public ApiResponse<Map<String,Object>> deleteFence(@PathVariable String id, HttpServletRequest request) {
        scenario.check(request, Scenario.STATE_CONFLICT);
        return ApiResponse.ok(Map.of("id",id,"deleted",true));
    }

    private void requireLocation(Double lng, Double lat) {
        if (lng == null || lat == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "lng and lat are required");
        }
    }
}
