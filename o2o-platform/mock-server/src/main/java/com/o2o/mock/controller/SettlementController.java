package com.o2o.mock.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.mock.MockData;
import com.o2o.mock.MockSettlement;
import com.o2o.mock.Scenario;
import com.o2o.mock.ScenarioHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 清分与分账：MVP 记账/对账、V2 自动分账与回退
 */
@RestController
public class SettlementController {

    private final MockData data;
    private final MockSettlement book;
    private final ScenarioHelper scenario;
    private final java.util.concurrent.ConcurrentMap<String,String> merchantApplications = new java.util.concurrent.ConcurrentHashMap<>();

    public SettlementController(MockData data, ScenarioHelper scenario, MockSettlement book) {
        this.book=book;
        this.data = data;
        this.scenario = scenario;
    }

    @GetMapping("/api/v1/settlements/ledger")
    public ApiResponse<Map<String, Object>> ledger(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam Map<String,String> query) {
        return ApiResponse.ok(book.ledger(query,page,pageSize));
    }

    @GetMapping("/api/v1/settlements/summary")
    public ApiResponse<Map<String,Object>> summary(@RequestParam Map<String,String> query) {
        return ApiResponse.ok(book.summary(query));
    }

    @GetMapping("/api/v1/settlements/statements")
    public ApiResponse<Map<String,Object>> statements(@RequestParam Map<String,String> query,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize) {
        return ApiResponse.ok(book.statements(query,page,pageSize));
    }

    @PostMapping("/api/v1/settlements/statements/export")
    public ApiResponse<Map<String, Object>> export(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null || body.get("period") == null || body.get("format") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "period and format are required");
        }
        return ApiResponse.ok(data.writeExample("postV1SettlementsStatementsExport",body));
    }

    @PostMapping("/api/v2/profit-share/execute")
    public ApiResponse<Map<String, Object>> execute(@RequestBody(required = false) Map<String, Object> body,
                                                     HttpServletRequest request) {
        scenario.check(request, Scenario.TIMEOUT, Scenario.UNAVAILABLE, Scenario.STATE_CONFLICT);
        if (body == null || body.get("orderNo") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String order=body.get("orderNo").toString();
        if (body.get("merchantOnboarding") instanceof Map<?,?> application) {
            if (Boolean.TRUE.equals(body.get("reconcile"))) throw new BizException(ErrorCode.INVALID_PARAMETER);
            String party=switch (String.valueOf(application.get("partyType"))) {
                case "WAREHOUSE" -> "WH-1001";
                case "MARKET" -> "MKT-001";
                default -> throw new BizException(ErrorCode.INVALID_PARAMETER);
            };
            String reference=String.valueOf(application.get("applicationRef"));
            if (!reference.matches("[A-Za-z0-9_-]{1,64}")) throw new BizException(ErrorCode.INVALID_PARAMETER);
            String existing=merchantApplications.putIfAbsent(party,reference);
            if (existing!=null && !existing.equals(reference)) throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT);
            return ApiResponse.ok(Map.of("orderNo",order,"partyId",party,"merchantId","MCH-"+party,"status","ACTIVE"));
        }
        if (Boolean.TRUE.equals(body.get("reconcile"))) {
            return ApiResponse.ok(book.reconcile(order));
        }
        var result = data.example("postV2ProfitShareExecute");
        return ApiResponse.ok(book.execute(body.get("orderNo").toString(),result));
    }

    @PostMapping("/api/v2/profit-share/rollback")
    public ApiResponse<Map<String, Object>> rollback(@RequestBody(required = false) Map<String, Object> body,
                                                      HttpServletRequest request) {
        scenario.check(request, Scenario.TIMEOUT, Scenario.UNAVAILABLE, Scenario.STATE_CONFLICT);
        if (body == null || body.get("orderNo") == null || body.get("refundNo") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo and refundNo are required");
        }
        return ApiResponse.ok(Map.of(
                "rollbackNo", book.rollback(body.get("orderNo").toString(),body.get("refundNo").toString()),
                "orderNo", body.get("orderNo"),
                "status", "ROLLBACKED"
        ));
    }
}
