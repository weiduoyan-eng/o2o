package com.o2o.trade.dto;

/**
 * POST /api/v1/callbacks/payment 请求体
 */
public class PaymentCallbackRequest {

    private String payNo;
    private String orderNo;
    private String result;
    private String amount;
    private String paidAt;

    public String getPayNo() { return payNo; }
    public void setPayNo(String payNo) { this.payNo = payNo; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getPaidAt() { return paidAt; }
    public void setPaidAt(String paidAt) { this.paidAt = paidAt; }
}
