package com.o2o.trade.controller;

import com.o2o.common.IdempotencyFilter;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.ProfitShareExecuteRequest;
import com.o2o.trade.dto.ProfitShareExecuteResponse;
import com.o2o.trade.dto.ProfitShareRollbackRequest;
import com.o2o.trade.service.ProfitShareService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * V2 电商收付通分账与回退（内部定时 / 内部调用，HQ 鉴权）。
 */
@RestController
@RequestMapping("/api/v2/profit-share")
public class ProfitShareController {

    private final ProfitShareService profitShareService;
    private final com.o2o.trade.service.MerchantShareChannel channel;

    public ProfitShareController(ProfitShareService profitShareService, com.o2o.trade.service.MerchantShareChannel channel) {
        this.channel=channel;
        this.profitShareService = profitShareService;
    }

    @PostMapping("/execute")
    @RequireRole(Role.HQ)
    public ApiResponse<?> execute(
            @RequestBody(required = false) ProfitShareExecuteRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Mock-Skip-Delay", required = false) String skipDelay,
            @RequestHeader(value = "X-Mock-Fail-Provider", required = false) String failProvider) {
        if (request != null && request.getMerchantOnboarding()!=null) {
            if (request.isReconcile()) throw new com.o2o.common.BizException(com.o2o.common.ErrorCode.INVALID_PARAMETER);
            return ApiResponse.ok(channel.onboard(request.getOrderNo(),request.getMerchantOnboarding()));
        }
        if (request != null && request.isReconcile()) return ApiResponse.ok(profitShareService.reconcile(request.getOrderNo()));
        return ApiResponse.ok(profitShareService.execute(request, IdempotencyFilter.scopedKey(idempotencyKey, "profit-share/execute"),
                "true".equalsIgnoreCase(skipDelay), failProvider));
    }

    @PostMapping("/rollback")
    @RequireRole(Role.HQ)
    public ApiResponse<java.util.Map<String,Object>> rollback(
            @RequestBody(required = false) ProfitShareRollbackRequest request,
            @RequestHeader(value = "X-Mock-Fail-Provider", required = false) String failProvider) {
        String number = profitShareService.rollback(request, failProvider);
        return ApiResponse.ok(java.util.Map.of("orderNo",request.getOrderNo(),"rollbackNo",number,"status","ROLLBACKED"));
    }
}
