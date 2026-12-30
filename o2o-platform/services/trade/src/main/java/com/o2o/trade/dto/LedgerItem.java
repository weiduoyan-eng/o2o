package com.o2o.trade.dto;

import java.math.BigDecimal;

/**
 * 清分流水明细项（按订单快照 20:5:75 比例记账）。
 */
public class LedgerItem {
    private String orderNo;
    private String partyType;
    private String partyId;
    private BigDecimal ratio;
    private String amount;
    private String rollbackedAmount;
    public String getRollbackedAmount() { return rollbackedAmount; }
    public String getNetAmount() { return new BigDecimal(amount).subtract(new BigDecimal(rollbackedAmount)).toPlainString(); }
    private String status;
    private String period;
    private String createdAt;

    public LedgerItem(String orderNo, String partyType, String partyId, BigDecimal ratio,
                      String amount, String rollbackedAmount, String status, String period, String createdAt) {
        this.orderNo = orderNo;
        this.partyType = partyType;
        this.partyId = partyId;
        this.ratio = ratio;
        this.amount = amount;
        this.rollbackedAmount = rollbackedAmount;
        this.status = status;
        this.period = period;
        this.createdAt = createdAt;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public String getPartyType() {
        return partyType;
    }

    public String getPartyId() {
        return partyId;
    }

    public BigDecimal getRatio() {
        return ratio;
    }

    public String getAmount() {
        return amount;
    }

    public String getStatus() {
        return status;
    }

    public String getPeriod() {
        return period;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
