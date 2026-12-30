package com.o2o.trade.dto;

/**
 * POST /api/v1/orders/{orderNo}/cancel 请求体
 */
public class CancelOrderRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
