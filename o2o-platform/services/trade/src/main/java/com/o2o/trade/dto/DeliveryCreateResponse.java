package com.o2o.trade.dto;

/**
 * POST /api/v1/deliveries 响应 data
 */
public record DeliveryCreateResponse(
        String deliveryNo,
        String provider,
        String status,
        int etaMinutes,
        String fee,
        int attempts,
        boolean switched) {}
