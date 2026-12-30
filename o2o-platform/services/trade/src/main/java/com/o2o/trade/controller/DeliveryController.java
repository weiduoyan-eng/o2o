package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.IdempotencyFilter;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.DeliveryCreateRequest;
import com.o2o.trade.dto.DeliveryCreateResponse;
import com.o2o.trade.dto.DeliveryEscalateRequest;
import com.o2o.trade.dto.DeliveryTipRequest;
import com.o2o.trade.dto.DeliveryTrackResponse;
import com.o2o.trade.service.DeliveryCreateService;
import com.o2o.trade.service.DeliveryEscalationService;
import com.o2o.trade.service.DeliveryTipService;
import com.o2o.trade.service.DeliveryTrackService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.o2o.trade.service.DeliveryTimeoutService;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;

/**
 * POST /api/v1/deliveries · 内部/后台创建三方跑腿配送单
 * 主运力失败自动重试并切换备用运力；全部失败返回 50002（HTTP 503）。
 */
@RestController
@RequestMapping("/api/v1/deliveries")
public class DeliveryController {

    private final DeliveryTimeoutService timeouts;
    private final DeliveryCreateService deliveryCreateService;
    private final DeliveryTrackService deliveryTrackService;
    private final DeliveryTipService deliveryTipService;
    private final DeliveryEscalationService deliveryEscalationService;

    public DeliveryController(DeliveryCreateService deliveryCreateService,
                              DeliveryTrackService deliveryTrackService,
                              DeliveryTipService deliveryTipService,
                              DeliveryEscalationService deliveryEscalationService, DeliveryTimeoutService timeouts) {
        this.timeouts = timeouts;
        this.deliveryCreateService = deliveryCreateService;
        this.deliveryTrackService = deliveryTrackService;
        this.deliveryTipService = deliveryTipService;
        this.deliveryEscalationService = deliveryEscalationService;
    }

    @PostMapping
    @RequireRole(Role.HQ)
    public ApiResponse<DeliveryCreateResponse> create(
            @RequestHeader(value = "X-Mock-Fail-Provider", required = false) String failProvider,
            @RequestBody(required = false) DeliveryCreateRequest request) {
        return ApiResponse.ok(deliveryCreateService.create(request, failProvider));
    }

    @GetMapping("/{deliveryNo}/track")
    @RequireRole(Role.CONSUMER)
    public ApiResponse<DeliveryTrackResponse> track(@PathVariable String deliveryNo) {
        return ApiResponse.ok(deliveryTrackService.track(deliveryNo, UserContext.userId()));
    }

    /** POST /api/v1/deliveries/{deliveryNo}/tip · 发单超时自动小额加价（配置中心金额） */
    @PostMapping("/{deliveryNo}/tip")
    @RequireRole(Role.HQ)
    public ApiResponse<java.util.Map<String,Object>> tip(@PathVariable String deliveryNo,
                                 @RequestHeader(value = IdempotencyFilter.HEADER, required = false) String idempotencyKey,
                                 @RequestBody(required = false) DeliveryTipRequest request) {
        deliveryTipService.tip(deliveryNo, request, IdempotencyFilter.scopedKey(idempotencyKey, deliveryNo));
        return ApiResponse.ok(java.util.Map.of("deliveryNo",deliveryNo,"tipAmount",request.getAmount(),"accepted",true));
    }

    /** POST /api/v1/deliveries/{deliveryNo}/escalate · 超时治理（语音外呼 / 加价 / 备用运力） */
    @PostMapping("/{deliveryNo}/escalate")
    @RequireRole(Role.HQ)
    public ApiResponse<java.util.Map<String,Object>> escalate(@PathVariable String deliveryNo,
                                      @RequestHeader(value = IdempotencyFilter.HEADER, required = false) String idempotencyKey,
                                      @RequestHeader(value = "X-Mock-Fail-Provider", required = false) String failProvider,
                                      @RequestBody(required = false) DeliveryEscalateRequest request) {
        if ("AUTO_CHECK".equals(request.getAction())) {
            if (!"SCHEDULED".equals(request.getReason())) throw new BizException(ErrorCode.INVALID_PARAMETER);
            var actions = timeouts.check(deliveryNo,null);
            return ApiResponse.ok(java.util.Map.of("deliveryNo",deliveryNo,"action","AUTO_CHECK",
                    "executed",!actions.isEmpty(),"actions",actions));
        }
        deliveryEscalationService.escalate(deliveryNo, request, IdempotencyFilter.scopedKey(idempotencyKey, deliveryNo), failProvider);
        return ApiResponse.ok(java.util.Map.of("deliveryNo",deliveryNo,"action",request.getAction(),"executed",true));
    }
}
