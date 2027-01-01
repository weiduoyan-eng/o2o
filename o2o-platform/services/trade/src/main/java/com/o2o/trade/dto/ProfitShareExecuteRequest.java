package com.o2o.trade.dto;

/**
 * POST /api/v2/profit-share/execute 请求体。
 */
public class ProfitShareExecuteRequest {
    private String orderNo;
    private MerchantApplication merchantOnboarding;
    private boolean reconcile;

    public record MerchantApplication(String partyType, String applicationRef) {}
    public MerchantApplication getMerchantOnboarding() { return merchantOnboarding; }
    public void setMerchantOnboarding(MerchantApplication value) { merchantOnboarding = value; }
    public boolean isReconcile() { return reconcile; }
    public void setReconcile(boolean value) { reconcile = value; }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }
}
