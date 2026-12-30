package com.o2o.trade.dto;

/**
 * POST /api/v1/admin/orders/{orderNo}/intervene 请求体
 */
public class AdminOrderInterveneRequest {

    private String action;
    private String reason;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
