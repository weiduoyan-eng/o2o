package com.o2o.trade.dto;

import java.math.BigDecimal;

/**
 * 订单固化分账比例：仓库 20% / 市场 5% / 总部 75%
 */
public class SplitRatio {

    public static final SplitRatio FIXED = new SplitRatio(
            new BigDecimal("0.20"), new BigDecimal("0.05"), new BigDecimal("0.75"));

    private final BigDecimal warehouse;
    private final BigDecimal market;
    private final BigDecimal hq;

    public SplitRatio(BigDecimal warehouse, BigDecimal market, BigDecimal hq) {
        this.warehouse = warehouse;
        this.market = market;
        this.hq = hq;
    }

    public BigDecimal getWarehouse() { return warehouse; }
    public BigDecimal getMarket() { return market; }
    public BigDecimal getHq() { return hq; }
}
