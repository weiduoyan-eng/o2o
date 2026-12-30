package com.o2o.trade.dto;

import java.util.List;

/**
 * POST /api/v1/orders/{orderNo}/refund 请求体
 */
public class RefundRequest {

    private String reason;
    private List<String> evidence;
    private String amount;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public List<String> getEvidence() { return evidence; }
    public void setEvidence(List<String> evidence) { this.evidence = evidence; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
}
