package com.o2o.trade.dto;

/**
 * POST /api/v2/profit-share/rollback 请求体。
 */
public class ProfitShareRollbackRequest {
    private String orderNo;
    private String refundNo;

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getRefundNo() {
        return refundNo;
    }

    public void setRefundNo(String refundNo) {
        this.refundNo = refundNo;
    }
}
