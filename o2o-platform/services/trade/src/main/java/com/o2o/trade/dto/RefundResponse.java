package com.o2o.trade.dto;

/**
 * POST /api/v1/orders/{orderNo}/refund 响应 data
 */
public class RefundResponse {

    private final String orderNo;
    private final String status;
    private final String refundNo;
    private final String amount;

    public RefundResponse(String orderNo, String status, String refundNo, String amount) {
        this.orderNo = orderNo;
        this.status = status;
        this.refundNo = refundNo;
        this.amount = amount;
    }

    public String getOrderNo() { return orderNo; }
    public String getStatus() { return status; }
    public String getRefundNo() { return refundNo; }
    public String getAmount() { return amount; }
}
