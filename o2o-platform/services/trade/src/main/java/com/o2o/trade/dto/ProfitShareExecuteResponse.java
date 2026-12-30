package com.o2o.trade.dto;

import java.util.List;

/**
 * POST /api/v2/profit-share/execute 响应 data。
 */
public class ProfitShareExecuteResponse {
    private String orderNo;
    private String shareNo;
    private String status;
    private List<ProfitShareReceiver> receivers;

    public ProfitShareExecuteResponse(String orderNo, String shareNo, String status,
                                      List<ProfitShareReceiver> receivers) {
        this.orderNo = orderNo;
        this.shareNo = shareNo;
        this.status = status;
        this.receivers = receivers;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public String getShareNo() {
        return shareNo;
    }

    public String getStatus() {
        return status;
    }

    public List<ProfitShareReceiver> getReceivers() {
        return receivers;
    }
    private String triggerAt;
    public String getTriggerAt() { return triggerAt; }
    public void setTriggerAt(String triggerAt) { this.triggerAt = triggerAt; }
}
