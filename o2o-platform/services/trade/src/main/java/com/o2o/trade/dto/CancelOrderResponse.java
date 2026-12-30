package com.o2o.trade.dto;

/**
 * POST /api/v1/orders/{orderNo}/cancel 响应 data
 */
public class CancelOrderResponse {

    private final String orderNo;
    private final String status;
    private final boolean released;

    public CancelOrderResponse(String orderNo, String status, boolean released) {
        this.orderNo = orderNo;
        this.status = status;
        this.released = released;
    }

    public String getOrderNo() { return orderNo; }
    public String getStatus() { return status; }
    public boolean isReleased() { return released; }
}
