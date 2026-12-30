package com.o2o.trade.dto;

import java.util.List;

/**
 * GET /api/v1/admin/dashboard/overview 响应 data：数据看板总览（V2）
 */
public record DashboardOverviewResponse(
        long orderCount,
        String gmv,
        double avgFulfillMinutes,
        double onTimeRate,
        SettlementAmount settlementAmount,
        List<TrendPoint> trend,
        int days) {

    public record SettlementAmount(String warehouse, String market, String hq) {}

    public record TrendPoint(String date, int orders, String gmv) {}
}
