package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.LedgerPageResponse;
import com.o2o.trade.dto.StatementPageResponse;
import com.o2o.trade.dto.SettlementSummaryResponse;
import com.o2o.trade.service.SettlementLedgerService;
import com.o2o.trade.service.SettlementStatementService;
import com.o2o.trade.service.SettlementSummaryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/settlements/ledger · 清分流水明细（后台 / 联营商，HQ 角色鉴权）。
 */
@RestController
@RequestMapping("/api/v1/settlements")
public class SettlementLedgerController {

    private final SettlementLedgerService settlementLedgerService;
    private final SettlementSummaryService settlementSummaryService;
    private final SettlementStatementService settlementStatementService;

    public SettlementLedgerController(SettlementLedgerService settlementLedgerService,
                                      SettlementSummaryService settlementSummaryService,
                                      SettlementStatementService settlementStatementService) {
        this.settlementLedgerService = settlementLedgerService;
        this.settlementSummaryService = settlementSummaryService;
        this.settlementStatementService = settlementStatementService;
    }

    @GetMapping("/ledger")
    @RequireRole(Role.HQ)
    public ApiResponse<LedgerPageResponse> ledger(
            @RequestParam(required = false) String partyType,
            @RequestParam(required = false) String partyId,
            @RequestParam(required = false) String periodStart,
            @RequestParam(required = false) String periodEnd,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(settlementLedgerService.query(
                partyType, partyId, periodStart, periodEnd, page, pageSize));
    }

    @GetMapping("/summary")
    @RequireRole(Role.HQ)
    public ApiResponse<SettlementSummaryResponse> summary(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String partyType,
            @RequestParam(required = false) String partyId,
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(settlementSummaryService.summary(period, partyType, partyId, status));
    }

    @GetMapping("/statements")
    @RequireRole(Role.HQ)
    public ApiResponse<StatementPageResponse> statements(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String partyId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(settlementStatementService.query(period, partyId, page, pageSize));
    }
}
