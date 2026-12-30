package com.o2o.trade.dto;

/**
 * POST /api/v1/deliveries/{deliveryNo}/escalate 请求体。
 * action: VOICE_CALL / ADD_TIP / SWITCH_PROVIDER
 * reason: WAREHOUSE_TIMEOUT / RIDER_TIMEOUT
 */
public class DeliveryEscalateRequest {

    private String action;
    private String reason;

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
