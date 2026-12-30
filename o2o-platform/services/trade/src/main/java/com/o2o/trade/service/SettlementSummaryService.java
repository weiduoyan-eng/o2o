package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.SettlementSummaryResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GET /api/v1/settlements/summary · 清分汇总统计（按主体 / 账期，财务对账与数据看板）。
 * 基于 t_settlement_ledger 实时聚合，按状态区分有效记账与退款冲销金额。
 */
@Service
public class SettlementSummaryService {

    private static final List<String> PARTY_ORDER = List.of("WAREHOUSE", "MARKET", "HQ");
    private static final Set<String> PARTY_TYPES = Set.copyOf(PARTY_ORDER);
    private static final Set<String> STATUSES = Set.of("LEDGERED", "SHARING", "SHARED", "ROLLBACKED");
    private static final DateTimeFormatter PERIOD_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private final JdbcTemplate jdbc;

    public SettlementSummaryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @org.springframework.transaction.annotation.Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public SettlementSummaryResponse summary(String period, String partyType, String partyId, String status) {
        String p = clean(period);
        String type = clean(partyType);
        String id = clean(partyId);
        String st = clean(status);
        if (!p.isEmpty() && !isValidPeriod(p)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid period (expected yyyy-MM): " + p);
        }
        if (!type.isEmpty() && !PARTY_TYPES.contains(type)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid partyType: " + type);
        }
        if (!st.isEmpty() && !STATUSES.contains(st)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid status: " + st);
        }

        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (!p.isEmpty()) {
            where.append(" AND period = ?");
            args.add(p);
        }
        if (!type.isEmpty()) {
            where.append(" AND party_type = ?");
            args.add(type);
        }
        if (!id.isEmpty()) {
            where.append(" AND party_id = ?");
            args.add(id);
        }
        if (!st.isEmpty()) {
            where.append(" AND status = ?");
            args.add(st);
        }

        Map<String, Agg> partyAgg = new LinkedHashMap<>();
        Map<String, Agg> periodAgg = new LinkedHashMap<>();
        Agg total = new Agg();
        jdbc.query("SELECT party_type, period, status, COUNT(*) AS cnt, SUM(amount) AS amt, SUM(reversed_amount) AS reversed "
                        + "FROM t_settlement_ledger" + where + " GROUP BY party_type, period, status",
                rs -> {
                    String pt = rs.getString("party_type");
                    String pd = rs.getString("period");
                    BigDecimal reversed = rs.getBigDecimal("reversed");
                    long cnt = rs.getLong("cnt");
                    BigDecimal amt = rs.getBigDecimal("amt");
                    BigDecimal value = amt == null ? BigDecimal.ZERO : amt;
                    total.add(cnt, value, reversed);
                    partyAgg.computeIfAbsent(pt, k -> new Agg()).add(cnt, value, reversed);
                    periodAgg.computeIfAbsent(pd, k -> new Agg()).add(cnt, value, reversed);
                }, args.toArray());

        List<SettlementSummaryResponse.PartySummary> byParty = new ArrayList<>();
        for (String pt : PARTY_ORDER) {
            if (!type.isEmpty() && !type.equals(pt)) {
                continue;
            }
            Agg agg = partyAgg.getOrDefault(pt, new Agg());
            byParty.add(new SettlementSummaryResponse.PartySummary(pt, agg.count,
                    money(agg.amount), money(agg.ledgered), money(agg.rollbacked)));
        }
        Long orderCount = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT order_no) FROM t_settlement_ledger" + where, Long.class, args.toArray());
        List<SettlementSummaryResponse.PeriodSummary> byPeriod = periodAgg.entrySet().stream()
                .sorted(Map.Entry.<String, Agg>comparingByKey().reversed())
                .map(e -> new SettlementSummaryResponse.PeriodSummary(e.getKey(), e.getValue().count,
                        money(e.getValue().amount), money(e.getValue().ledgered), money(e.getValue().rollbacked)))
                .toList();
        var response = new SettlementSummaryResponse(total.count, money(total.amount), money(total.ledgered),
                money(total.rollbacked), orderCount == null ? 0L : orderCount, byParty, byPeriod);
        var issues = jdbc.query("SELECT order_no,result FROM t_settlement_check WHERE result<>'BALANCED' ORDER BY order_no LIMIT 20",
                (rs,n) -> new SettlementSummaryResponse.Issue(rs.getString(1),rs.getString(2)));
        response.setReconciliation(jdbc.queryForObject("SELECT COUNT(*),COUNT(CASE WHEN result<>'BALANCED' THEN 1 END) FROM t_settlement_check",
                (rs,n) -> new SettlementSummaryResponse.Reconciliation(rs.getLong(1),rs.getLong(2),issues)));
        return response;
    }

    private static String money(BigDecimal value) {
        return value.setScale(2).toPlainString();
    }

    private static boolean isValidPeriod(String value) {
        if (!value.matches("\\d{4}-(0[1-9]|1[0-2])")) {
            return false;
        }
        try {
            java.time.YearMonth.parse(value, PERIOD_FMT);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static class Agg {
        long count;
        BigDecimal amount = BigDecimal.ZERO;
        BigDecimal ledgered = BigDecimal.ZERO;
        BigDecimal rollbacked = BigDecimal.ZERO;

        void add(long cnt, BigDecimal amt, BigDecimal reversed) {
            count += cnt;
            amount = amount.add(amt);
            rollbacked = rollbacked.add(reversed);
            ledgered = ledgered.add(amt.subtract(reversed));
        }
    }
}
