package com.o2o.trade.dto;

/**
 * POST /api/v2/profit-share/execute 请求体。
 */
public class ProfitShareExecuteRequest {
    private String orderNo;

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }
}
