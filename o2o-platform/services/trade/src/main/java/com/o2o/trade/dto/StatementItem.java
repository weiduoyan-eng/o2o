package com.o2o.trade.dto;

/**
 * 多方对账单条目（按账期 + 清分主体生成，供财务导出前预览与核对）。
 */
public class StatementItem {
    private String statementNo;
    private String period;
    private String partyType;
    private String partyId;
    private long orderCount;
    private long itemCount;
    private String grossAmount;
    private String ledgeredAmount;
    private String rollbackedAmount;
    private String netAmount;
    private String status;

    public StatementItem(String statementNo, String period, String partyType, String partyId,
                         long orderCount, long itemCount, String grossAmount, String ledgeredAmount,
                         String rollbackedAmount, String netAmount, String status) {
        this.statementNo = statementNo;
        this.period = period;
        this.partyType = partyType;
        this.partyId = partyId;
        this.orderCount = orderCount;
        this.itemCount = itemCount;
        this.grossAmount = grossAmount;
        this.ledgeredAmount = ledgeredAmount;
        this.rollbackedAmount = rollbackedAmount;
        this.netAmount = netAmount;
        this.status = status;
    }

    public String getStatementNo() {
        return statementNo;
    }

    public String getPeriod() {
        return period;
    }

    public String getPartyType() {
        return partyType;
    }

    public String getPartyId() {
        return partyId;
    }

    public long getOrderCount() {
        return orderCount;
    }

    public long getItemCount() {
        return itemCount;
    }

    public String getGrossAmount() {
        return grossAmount;
    }

    public String getLedgeredAmount() {
        return ledgeredAmount;
    }

    public String getRollbackedAmount() {
        return rollbackedAmount;
    }

    public String getNetAmount() {
        return netAmount;
    }

    public String getStatus() {
        return status;
    }
    public String getAmount() { return getNetAmount(); }
}
