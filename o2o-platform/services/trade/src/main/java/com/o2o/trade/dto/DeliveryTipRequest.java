package com.o2o.trade.dto;

/**
 * POST /api/v1/deliveries/{deliveryNo}/tip 请求体。
 * amount 由配置中心下发（字符串金额，避免浮点精度丢失）。
 */
public class DeliveryTipRequest {

    private String amount;

    public String getAmount() {
        return amount;
    }

    public void setAmount(String amount) {
        this.amount = amount;
    }
}
