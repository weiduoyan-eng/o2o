package com.o2o.trade.dto;

import java.util.Map;

/**
 * POST /api/v1/orders/{orderNo}/pay 响应 data
 */
public class PayDataResponse {

    private final String payNo;
    private final Map<String, String> paymentParams;

    public PayDataResponse(String payNo, Map<String, String> paymentParams) {
        this.payNo = payNo;
        this.paymentParams = paymentParams;
    }

    public String getPayNo() { return payNo; }
    public Map<String, String> getPaymentParams() { return paymentParams; }
}
