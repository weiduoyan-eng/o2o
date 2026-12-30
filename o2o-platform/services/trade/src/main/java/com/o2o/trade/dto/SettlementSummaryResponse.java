package com.o2o.trade.dto;

import java.util.List;

/**
 * 清分汇总统计响应（按主体 / 账期维度聚合，供财务对账与数据看板使用）。
 */
public class SettlementSummaryResponse {
    private long totalCount;
    private String totalAmount;
    private Reconciliation reconciliation;
    public record Reconciliation(long checkedOrders, long mismatchCount, List<Issue> issues) {}
    public record Issue(String orderNo, String result) {}
    public Reconciliation getReconciliation() { return reconciliation; }
    public void setReconciliation(Reconciliation value) { reconciliation=value; }
    public String getNetAmount() { return ledgeredAmount; }
    private String ledgeredAmount;
    private String rollbackedAmount;
    private long orderCount;
    private List<PartySummary> byParty;
    private List<PeriodSummary> byPeriod;

    public SettlementSummaryResponse(long totalCount, String totalAmount, String ledgeredAmount,
                                     String rollbackedAmount, long orderCount,
                                     List<PartySummary> byParty, List<PeriodSummary> byPeriod) {
        this.totalCount = totalCount;
        this.totalAmount = totalAmount;
        this.ledgeredAmount = ledgeredAmount;
        this.rollbackedAmount = rollbackedAmount;
        this.orderCount = orderCount;
        this.byParty = byParty;
        this.byPeriod = byPeriod;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public String getTotalAmount() {
        return totalAmount;
    }

    public String getLedgeredAmount() {
        return ledgeredAmount;
    }

    public String getRollbackedAmount() {
        return rollbackedAmount;
    }

    public long getOrderCount() {
        return orderCount;
    }

    public List<PartySummary> getByParty() {
        return byParty;
    }

    public List<PeriodSummary> getByPeriod() {
        return byPeriod;
    }

    public static class PartySummary {
        private final String partyType;
        private final long count;
        private final String amount;
        private final String ledgeredAmount;
        private final String rollbackedAmount;

        public PartySummary(String partyType, long count, String amount,
                            String ledgeredAmount, String rollbackedAmount) {
            this.partyType = partyType;
            this.count = count;
            this.amount = amount;
            this.ledgeredAmount = ledgeredAmount;
            this.rollbackedAmount = rollbackedAmount;
        }

        public String getPartyType() {
            return partyType;
        }

        public long getCount() {
            return count;
        }

        public String getAmount() {
            return amount;
        }

        public String getLedgeredAmount() {
            return ledgeredAmount;
        }

        public String getRollbackedAmount() {
            return rollbackedAmount;
        }
    }

    public static class PeriodSummary {
        private final String period;
        private final long count;
        private final String amount;
        private final String ledgeredAmount;
        private final String rollbackedAmount;

        public PeriodSummary(String period, long count, String amount,
                             String ledgeredAmount, String rollbackedAmount) {
            this.period = period;
            this.count = count;
            this.amount = amount;
            this.ledgeredAmount = ledgeredAmount;
            this.rollbackedAmount = rollbackedAmount;
        }

        public String getPeriod() {
            return period;
        }

        public long getCount() {
            return count;
        }

        public String getAmount() {
            return amount;
        }

        public String getLedgeredAmount() {
            return ledgeredAmount;
        }

        public String getRollbackedAmount() {
            return rollbackedAmount;
        }
    }

    private String partyAmount(String type) {
        return byParty.stream().filter(p -> type.equals(p.getPartyType()))
                .map(PartySummary::getAmount).findFirst().orElse("0.00");
    }
    public String getWarehouse() { return partyAmount("WAREHOUSE"); }
    public String getMarket() { return partyAmount("MARKET"); }
    public String getHq() { return partyAmount("HQ"); }
    public String getPeriod() { return byPeriod.size() == 1 ? byPeriod.get(0).getPeriod() : "ALL"; }

}
