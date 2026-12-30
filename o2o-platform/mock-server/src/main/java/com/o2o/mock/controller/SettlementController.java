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
 * 清分与分账：MVP 记账/对账、V2 自动分账与回退
 */
@RestController
public class SettlementController {

    private final MockData data;
    private final ScenarioHelper scenario;

    public SettlementController(MockData data, ScenarioHelper scenario) {
        this.data = data;
        this.scenario = scenario;
    }

    @GetMapping("/api/v1/settlements/ledger")
    public ApiResponse<Map<String, Object>> ledger(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String partyType,
            @RequestParam(required = false) String partyId,
            @RequestParam(required = false) String periodStart,
            @RequestParam(required = false) String periodEnd) {
        return ApiResponse.ok(data.example("getV1SettlementsLedger"));
    }

    @GetMapping("/api/v1/settlements/summary")
    public ApiResponse<Map<String, Object>> summary() {
        return ApiResponse.ok(data.example("getV1SettlementsSummary"));
    }

    @GetMapping("/api/v1/settlements/statements")
    public ApiResponse<Map<String, Object>> statements(@RequestParam(required = false) String period,
                                                        @RequestParam(required = false) String partyId) {
        return ApiResponse.ok(data.example("getV1SettlementsStatements"));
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
        var result = data.example("postV2ProfitShareExecute");
        result.put("orderNo",body.get("orderNo"));
        return ApiResponse.ok(result);
    }

    @PostMapping("/api/v2/profit-share/rollback")
    public ApiResponse<Map<String, Object>> rollback(@RequestBody(required = false) Map<String, Object> body,
                                                      HttpServletRequest request) {
        scenario.check(request, Scenario.TIMEOUT, Scenario.UNAVAILABLE, Scenario.STATE_CONFLICT);
        if (body == null || body.get("orderNo") == null || body.get("refundNo") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo and refundNo are required");
        }
        return ApiResponse.ok(Map.of(
                "rollbackNo", "PSR-20261222001",
                "orderNo", body.get("orderNo"),
                "status", "ROLLBACKED"
        ));
    }
}
