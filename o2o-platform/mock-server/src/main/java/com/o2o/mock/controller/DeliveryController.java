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
 * 履约配送：创建配送单、轨迹、加价、超时治理
 */
@RestController
@RequestMapping("/api/v1/deliveries")
public class DeliveryController {

    private final MockData data;
    private final ScenarioHelper scenario;

    private final com.o2o.mock.MockOrders orders;
    public DeliveryController(MockData data, ScenarioHelper scenario, com.o2o.mock.MockOrders orders) {
        this.orders = orders;
        this.data = data;
        this.scenario = scenario;
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest request) {
        scenario.check(request, Scenario.TIMEOUT, Scenario.UNAVAILABLE, Scenario.BIZ_ERROR);
        require(body, "orderNo", "pickupAddress", "deliveryAddress");
        return ApiResponse.ok(orders.delivery(body.get("orderNo").toString()));
    }

    @GetMapping("/{deliveryNo}/track")
    public ApiResponse<Map<String, Object>> track(@PathVariable String deliveryNo,
                                                   HttpServletRequest request) {
        scenario.check(request, Scenario.TIMEOUT, Scenario.UNAVAILABLE);
        return ApiResponse.ok(orders.track(deliveryNo));
    }

    @PostMapping("/{deliveryNo}/tip")
    public ApiResponse<Map<String, Object>> tip(@PathVariable String deliveryNo,
                                                 @RequestBody(required = false) Map<String, Object> body) {
        if (body == null || body.get("amount") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "amount is required");
        }
        return ApiResponse.ok(Map.of("deliveryNo", deliveryNo, "tipAmount", body.get("amount"), "accepted", true));
    }

    @PostMapping("/{deliveryNo}/escalate")
    public ApiResponse<Map<String, Object>> escalate(@PathVariable String deliveryNo,
                                                      @RequestBody(required = false) Map<String, Object> body,
                                                      HttpServletRequest request) {
        scenario.check(request, Scenario.TIMEOUT, Scenario.UNAVAILABLE, Scenario.STATE_CONFLICT);
        require(body, "action", "reason");
        return ApiResponse.ok(orders.escalate(deliveryNo, body.get("action").toString(),
                body.get("reason").toString(), request.getHeader("X-Mock-Elapsed-Seconds")));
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
