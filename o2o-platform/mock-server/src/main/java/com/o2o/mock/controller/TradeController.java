package com.o2o.mock.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.mock.MockData;
import com.o2o.mock.MockOrders;
import com.o2o.mock.Scenario;
import com.o2o.mock.ScenarioHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 交易核心：预校验、下单、订单查询、支付、取消、退款、签收、状态日志
 */
@RestController
@RequestMapping("/api/v1/orders")
public class TradeController {

    private final MockData data;
    private final ScenarioHelper scenario;

    private final MockOrders orders;

    public TradeController(MockData data, ScenarioHelper scenario, MockOrders orders) {
        this.orders = orders;
        this.data = data;
        this.scenario = scenario;
    }

    @PostMapping("/precheck")
    public ApiResponse<Map<String, Object>> precheck(@RequestBody(required = false) Map<String, Object> body,
                                                      HttpServletRequest request) {
        scenario.check(request, Scenario.INSUFFICIENT_STOCK, Scenario.NO_AVAILABLE_WAREHOUSE);
        if (body == null || body.get("items") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "items are required");
        }
        var result = data.precheck();
        data.price(result,body,true);
        return ApiResponse.ok(result);
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest request) {
        scenario.check(request, Scenario.INSUFFICIENT_STOCK, Scenario.STATE_CONFLICT, Scenario.BIZ_ERROR);
        if (body == null || body.get("items") == null || body.get("warehouseId") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "items and warehouseId are required");
        }
        return ApiResponse.ok(orders.create(body));
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam(defaultValue = "1") Integer page,
                                                  @RequestParam(defaultValue = "20") Integer pageSize,
                                                  @RequestParam(required = false) String status) {
        return ApiResponse.ok(orders.list(page, pageSize, status));
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable String orderNo) {
        return ApiResponse.ok(orders.detail(orderNo));
    }

    @PostMapping("/{orderNo}/pay")
    public ApiResponse<Map<String, Object>> pay(@PathVariable String orderNo,
                                                 @RequestBody(required = false) Map<String, Object> body,
                                                 HttpServletRequest request) {
        scenario.check(request, Scenario.ORDER_TIMEOUT, Scenario.STATE_CONFLICT, Scenario.TIMEOUT, Scenario.UNAVAILABLE);
        if (body == null || body.get("channel") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "channel is required");
        }
        return ApiResponse.ok(orders.pay(orderNo));
    }

    @PostMapping("/{orderNo}/cancel")
    public ApiResponse<Map<String, Object>> cancel(@PathVariable String orderNo,
                                                    @RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest request) {
        scenario.check(request, Scenario.STATE_CONFLICT);
        orders.transition(orderNo,"CANCELLED","PENDING_PAY");
        return ApiResponse.ok(Map.of("orderNo", orderNo, "status", "CANCELLED", "released", true));
    }

    @PostMapping("/{orderNo}/refund")
    public ApiResponse<Map<String, Object>> refund(@PathVariable String orderNo,
                                                    @RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest request) {
        scenario.check(request, Scenario.STATE_CONFLICT, Scenario.BIZ_ERROR);
        if (body == null || body.get("reason") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "reason is required");
        }
        String refundNo = orders.requestRefund(orderNo, body.get("amount"));
        return ApiResponse.ok(Map.of("orderNo", orderNo, "status", "REFUNDING", "refundNo", refundNo, "amount",orders.refundAmount(orderNo)));
    }

    @PostMapping("/{orderNo}/confirm-receipt")
    public ApiResponse<Map<String, Object>> confirmReceipt(@PathVariable String orderNo,
                                                            HttpServletRequest request) {
        scenario.check(request, Scenario.STATE_CONFLICT);
        if (!"COMPLETED".equals(orders.detail(orderNo).get("status"))) orders.transition(orderNo,"COMPLETED","DELIVERING");
        return ApiResponse.ok(Map.of("orderNo", orderNo, "status", "COMPLETED", "settlementTriggered", true, "ledgerCount",3));
    }

    @GetMapping("/{orderNo}/status-log")
    public ApiResponse<Map<String, Object>> statusLog(@PathVariable String orderNo) {
        return ApiResponse.ok(orders.history(orderNo));
    }
}
