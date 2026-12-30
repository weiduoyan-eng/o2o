package com.o2o.trade.dto;

/**
 * POST /api/v1/orders/{orderNo}/confirm-receipt 响应 data
 */
public class ConfirmReceiptResponse {

    private final String orderNo;
    private final String status;
    private final boolean settlementTriggered;
    private final int ledgerCount;

    public ConfirmReceiptResponse(String orderNo, String status, boolean settlementTriggered, int ledgerCount) {
        this.orderNo = orderNo;
        this.status = status;
        this.settlementTriggered = settlementTriggered;
        this.ledgerCount = ledgerCount;
    }

    public String getOrderNo() { return orderNo; }
    public String getStatus() { return status; }
    public boolean isSettlementTriggered() { return settlementTriggered; }
    public int getLedgerCount() { return ledgerCount; }
}
