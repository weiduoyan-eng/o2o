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
    private final java.util.Map<String,String> warehouseOwners = new java.util.concurrent.ConcurrentHashMap<>(
            Map.of("1001","W-001","1002","W-002","1003","W-003"));
    private final java.util.Map<String,String> audited = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.List<Map<String,Object>> audit = new java.util.concurrent.CopyOnWriteArrayList<>();

    private void record(String action, String order, String detail) {
        var actor = com.o2o.common.UserContext.get();
        var row = new java.util.LinkedHashMap<String,Object>();
        row.put("id",java.util.UUID.randomUUID().toString());
        row.put("orderNo",order);
        row.put("fromStatus",null);
        row.put("toStatus",null);
        row.put("operator",actor.userId());
        row.put("operatorRole",actor.role().name());
        row.put("action",action);
        row.put("remark",detail);
        row.put("traceId",org.slf4j.MDC.get("traceId"));
        row.put("source","OP_LOG");
        row.put("createdAt",MockData.NOW);
        audit.add(row);
    }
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
        var result = data.writeExample("postV1AdminWarehouses",body);
        warehouseOwners.put(result.get("id").toString(),body.get("ownerId").toString());
        return ApiResponse.ok(result);
    }

    @PutMapping("/warehouses/{id}/audit")
    public ApiResponse<Map<String, Object>> audit(@PathVariable String id,
                                                   @RequestBody(required = false) Map<String, Object> body) {
        require(body, "auditResult");
        if ("PASS".equals(audited.get(id))) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION);
        audited.put(id,body.get("auditResult").toString());
        record("WAREHOUSE_AUDIT",null,id);
        return ApiResponse.ok(data.writeExample("putV1AdminWarehousesIdAudit",body,"id",id,
                "status","PASS".equals(audited.get(id)) ? "OFFLINE" : "AUDITING"));
    }

    @PutMapping("/warehouses/{id}/status")
    public ApiResponse<Map<String, Object>> status(@PathVariable String id,
                                                    @RequestBody(required = false) Map<String, Object> body) {
        require(body, "status");
        var actor = com.o2o.common.UserContext.get();
        if (actor.role()==com.o2o.common.Role.WAREHOUSE && !actor.userId().equals(warehouseOwners.get(id)))
            throw new BizException(ErrorCode.FORBIDDEN);
        if ("REJECT".equals(audited.get(id))) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION);
        record("WAREHOUSE_STATUS",null,id);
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
        record("PRODUCT_CREATE",null,body.get("title").toString());
        return ApiResponse.ok(data.writeExample("postV1AdminProducts",body));
    }

    @PutMapping("/products/{id}")
    public ApiResponse<Map<String, Object>> updateProduct(@PathVariable String id,
                                                           @RequestBody(required = false) Map<String, Object> body) {
        if (body == null || body.isEmpty()) throw new BizException(ErrorCode.INVALID_PARAMETER);
        if (body.get("stock") instanceof Map<?,?> adjustment) {
            if (body.size()!=1) throw new BizException(ErrorCode.INVALID_PARAMETER);
            data.adjustStock(id,adjustment);
        }
        record(body.containsKey("stock") ? "STOCK_ADJUST" : "PRODUCT_UPDATE",null,id);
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
        record(body.get("action").toString(),orderNo,body.get("reason").toString());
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
        if (com.o2o.common.UserContext.hasRole(com.o2o.common.Role.WAREHOUSE))
            return ApiResponse.ok(Map.of("total",0,"page",page,"pageSize",pageSize,"list",java.util.List.of()));
        var rows = new java.util.ArrayList<>(audit);
        java.util.Collections.reverse(rows);
        if (rows.isEmpty()) return ApiResponse.ok(data.example("getV1AdminAuditLogs"));
        return ApiResponse.ok(Map.of("total",rows.size(),"page",page,"pageSize",pageSize,"list",rows.stream()
                .skip((long)(page-1)*pageSize).limit(pageSize).toList()));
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
