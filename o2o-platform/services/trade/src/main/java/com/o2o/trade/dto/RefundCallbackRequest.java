package com.o2o.trade.dto;

/**
 * POST /api/v1/callbacks/refund 请求体（三方退款结果通知）
 */
public class RefundCallbackRequest {

    private String refundNo;
    private String orderNo;
    private String result;
    private String amount;

    public String getRefundNo() {
        return refundNo;
    }

    public void setRefundNo(String refundNo) {
        this.refundNo = refundNo;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getAmount() {
        return amount;
    }

    public void setAmount(String amount) {
        this.amount = amount;
    }
}
