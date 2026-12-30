package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.DashboardOverviewResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据看板总览（V2）：基于 t_order / t_order_status_log / t_settlement_ledger 实时聚合。
 * orderCount / gmv 统计有效订单（排除 PENDING_PAY、CANCELLED）；
 * avgFulfillMinutes / onTimeRate 基于 COMPLETED 状态日志与下单时间（SLA 45 分钟）；
 * settlementAmount 按清分流水主体汇总（ROLLBACKED 冲销扣减）；trend 按日聚合近 N 天。
 */
@Service
public class AdminDashboardService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final long SLA_MINUTES = 45;

    private final JdbcTemplate jdbc;

    public AdminDashboardService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DashboardOverviewResponse overview(int days) {
        if (days < 1 || days > 30) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "days must be in 1..30");
        }
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(days - 1L);

        List<OrderAgg> orders = jdbc.query(
                "SELECT pay_amount, created_at FROM t_order "
                        + "WHERE status NOT IN ('PENDING_PAY','CANCELLED')",
                (rs, n) -> new OrderAgg(rs.getBigDecimal("pay_amount"), ts(rs.getObject("created_at"))));
        long orderCount = orders.size();
        BigDecimal gmv = BigDecimal.ZERO;
        Map<LocalDate, BigDecimal> trendGmv = new LinkedHashMap<>();
        Map<LocalDate, Integer> trendOrders = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = from.plusDays(i);
            trendGmv.put(date, BigDecimal.ZERO);
            trendOrders.put(date, 0);
        }
        for (OrderAgg o : orders) {
            BigDecimal amount = o.payAmount == null ? BigDecimal.ZERO : o.payAmount;
            gmv = gmv.add(amount);
            if (o.createdAt != null) {
                LocalDate date = o.createdAt.toLocalDate();
                if (!date.isBefore(from) && !date.isAfter(today)) {
                    trendGmv.merge(date, amount, BigDecimal::add);
                    trendOrders.merge(date, 1, Integer::sum);
                }
            }
        }

        List<FulfillRow> fulfillRows = jdbc.query(
                "SELECT o.order_no, o.created_at, MAX(l.created_at) AS completed_at "
                        + "FROM t_order o JOIN t_order_status_log l "
                        + "ON l.order_no = o.order_no AND l.to_status = 'COMPLETED' "
                        + "WHERE o.status = 'COMPLETED' "
                        + "GROUP BY o.order_no, o.created_at",
                (rs, n) -> new FulfillRow(rs.getString("order_no"),
                        ts(rs.getObject("created_at")), ts(rs.getObject("completed_at"))));
        long totalMinutes = 0;
        int onTimeCount = 0;
        for (FulfillRow row : fulfillRows) {
            if (row.createdAt() == null || row.completedAt() == null) continue;
            long minutes = Math.max(0, Duration.between(row.createdAt(), row.completedAt()).toMinutes());
            totalMinutes += minutes;
            if (minutes <= SLA_MINUTES) onTimeCount++;
        }
        double avgFulfillMinutes = fulfillRows.isEmpty() ? 0.0
                : round((double) totalMinutes / fulfillRows.size(), 1);
        double onTimeRate = fulfillRows.isEmpty() ? 0.0
                : round((double) onTimeCount / fulfillRows.size(), 3);

        Map<String, BigDecimal> settlement = new LinkedHashMap<>();
        settlement.put("WAREHOUSE", BigDecimal.ZERO);
        settlement.put("MARKET", BigDecimal.ZERO);
        settlement.put("HQ", BigDecimal.ZERO);
        jdbc.query("SELECT party_type, SUM(CASE WHEN status = 'ROLLBACKED' THEN -amount ELSE amount END) AS amt "
                        + "FROM t_settlement_ledger GROUP BY party_type",
                rs -> {
                    BigDecimal amt = rs.getBigDecimal("amt");
                    if (amt == null) return;
                    String partyType = rs.getString("party_type");
                    if (settlement.containsKey(partyType)) settlement.put(partyType, amt);
                });

        List<DashboardOverviewResponse.TrendPoint> trend = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = from.plusDays(i);
            trend.add(new DashboardOverviewResponse.TrendPoint(
                    date.format(DATE_FMT), trendOrders.get(date), money(trendGmv.get(date))));
        }
        return new DashboardOverviewResponse(orderCount, money(gmv), avgFulfillMinutes, onTimeRate,
                new DashboardOverviewResponse.SettlementAmount(
                        money(settlement.get("WAREHOUSE")), money(settlement.get("MARKET")),
                        money(settlement.get("HQ"))), trend, days);
    }

    private static double round(double value, int scale) {
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static LocalDateTime ts(Object value) {
        if (value instanceof LocalDateTime date) return date;
        return value instanceof Timestamp ts ? ts.toLocalDateTime() : null;
    }

    private record OrderAgg(BigDecimal payAmount, LocalDateTime createdAt) {}
    private record FulfillRow(String orderNo, LocalDateTime createdAt, LocalDateTime completedAt) {}
}
