package com.o2o.mock.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.mock.MockData;
import com.o2o.mock.Scenario;
import com.o2o.mock.ScenarioHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 后台管理：仓库审核、围栏配置、商品维护、订单干预、报表看板
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final MockData data;
    private final ScenarioHelper scenario;

    public AdminController(MockData data, ScenarioHelper scenario) {
        this.data = data;
        this.scenario = scenario;
    }

    @GetMapping("/warehouses")
    public ApiResponse<Map<String, Object>> warehouses(@RequestParam(defaultValue = "1") Integer page,
                                                        @RequestParam(defaultValue = "20") Integer pageSize,
                                                        @RequestParam(required = false) String status) {
        return ApiResponse.ok(data.example("getV1AdminWarehouses"));
    }

    @PostMapping("/warehouses")
    public ApiResponse<Map<String, Object>> createWarehouse(@RequestBody(required = false) Map<String, Object> body) {
        require(body, "name", "ownerId", "lng", "lat");
        return ApiResponse.ok(data.writeExample("postV1AdminWarehouses",body));
    }

    @PutMapping("/warehouses/{id}/audit")
    public ApiResponse<Map<String, Object>> audit(@PathVariable String id,
                                                   @RequestBody(required = false) Map<String, Object> body) {
        require(body, "auditResult");
        return ApiResponse.ok(data.writeExample("putV1AdminWarehousesIdAudit",body,"id",id));
    }

    @PutMapping("/warehouses/{id}/status")
    public ApiResponse<Map<String, Object>> status(@PathVariable String id,
                                                    @RequestBody(required = false) Map<String, Object> body) {
        require(body, "status");
        return ApiResponse.ok(data.writeExample("putV1AdminWarehousesIdStatus",body,"id",id));
    }

    @GetMapping("/products")
    public ApiResponse<Map<String, Object>> products(@RequestParam(defaultValue = "1") Integer page,
                                                      @RequestParam(defaultValue = "20") Integer pageSize,
                                                      @RequestParam(required = false) String shelfCode) {
        return ApiResponse.ok(data.example("getV1AdminProducts"));
    }

    @PostMapping("/products")
    public ApiResponse<Map<String, Object>> createProduct(@RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(data.writeExample("postV1AdminProducts",body));
    }

    @PutMapping("/products/{id}")
    public ApiResponse<Map<String, Object>> updateProduct(@PathVariable String id,
                                                           @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(data.writeExample("putV1AdminProductsId",body,"spuId",id));
    }

    @GetMapping("/orders")
    public ApiResponse<Map<String, Object>> orders(@RequestParam(defaultValue = "1") Integer page,
                                                    @RequestParam(defaultValue = "20") Integer pageSize,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String warehouseId) {
        return ApiResponse.ok(data.example("getV1AdminOrders"));
    }

    @PostMapping("/orders/{orderNo}/intervene")
    public ApiResponse<Map<String, Object>> intervene(@PathVariable String orderNo,
                                                       @RequestBody(required = false) Map<String, Object> body,
                                                       HttpServletRequest request) {
        scenario.check(request, Scenario.STATE_CONFLICT);
        require(body, "action", "reason");
        return ApiResponse.ok(data.writeExample("postV1AdminOrdersOrderNoIntervene",body,"orderNo",orderNo));
    }

    @GetMapping("/dashboard/overview")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(data.example("getV1AdminDashboardOverview"));
    }

    @GetMapping("/reports/fulfillment")
    public ApiResponse<Map<String, Object>> fulfillmentReport() {
        return ApiResponse.ok(data.example("getV1AdminReportsFulfillment"));
    }

    @GetMapping("/audit-logs")
    public ApiResponse<Map<String, Object>> auditLogs(@RequestParam(defaultValue = "1") Integer page,
                                                       @RequestParam(defaultValue = "20") Integer pageSize) {
        return ApiResponse.ok(data.example("getV1AdminAuditLogs"));
    }

    private void require(Map<String, Object> body, String... fields) {
        if (body == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "request body is required");
        }
        for (String field : fields) {
            if (!body.containsKey(field) || body.get(field) == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, field + " is required");
            }
        }
    }
}
