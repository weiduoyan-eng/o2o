package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.StatementItem;
import com.o2o.trade.dto.StatementPageResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * GET /api/v1/settlements/statements · 多方对账单列表（按账期 + 清分主体汇总生成）。
 * 数据来源于 t_settlement_ledger，与清分流水、汇总统计保持同一口径。
 */
@Service
public class SettlementStatementService {

    private static final DateTimeFormatter PERIOD_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final List<String> PARTY_ORDER = List.of("WAREHOUSE", "MARKET", "HQ");
    private final JdbcTemplate jdbc;

    public SettlementStatementService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public StatementPageResponse query(String period, String partyId, Integer page, Integer pageSize) {
        int pageNo = page == null ? 1 : page;
        int size = pageSize == null ? 20 : pageSize;
        if (pageNo < 1 || size < 1 || size > 100) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "page >= 1 and 1 <= pageSize <= 100");
        }
        List<StatementItem> all = all(period,partyId);
        int from = (int)Math.min((long)(pageNo-1)*size,all.size());
        return new StatementPageResponse(all.size(), all.subList(from, Math.min(from+size,all.size())));
    }

    public List<StatementItem> all(String period, String partyId) {
        String p = clean(period);
        String id = clean(partyId);
        if (!p.isEmpty() && !isValidPeriod(p)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid period (expected yyyy-MM): " + p);
        }

        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (!p.isEmpty()) {
            where.append(" AND period = ?");
            args.add(p);
        }
        if (!id.isEmpty()) {
            where.append(" AND party_id = ?");
            args.add(id);
        }

        List<StatementItem> all = jdbc.query(
                "SELECT period, party_type, party_id, COUNT(*) AS item_count, COUNT(DISTINCT order_no) AS order_count, "
                        + "SUM(amount) AS gross_amount, "
                        + "SUM(reversed_amount) AS rollbacked_amount "
                        + "FROM t_settlement_ledger" + where
                        + " GROUP BY period, party_type, party_id",
                (rs, n) -> {
                    String pd = rs.getString("period");
                    String type = rs.getString("party_type");
                    String pid = rs.getString("party_id");
                    BigDecimal gross = nullToZero(rs.getBigDecimal("gross_amount"));
                    BigDecimal rollbacked = nullToZero(rs.getBigDecimal("rollbacked_amount"));
                    BigDecimal ledgered = gross.subtract(rollbacked);
                    BigDecimal net = ledgered;
                    String statementNo = "ST-" + pd.replace("-", "") + "-" + pid;
                    return new StatementItem(statementNo, pd, type, pid,
                            rs.getLong("order_count"), rs.getLong("item_count"),
                            money(gross), money(ledgered), money(rollbacked), money(net),
                            rollbacked.compareTo(BigDecimal.ZERO) > 0 ? "ADJUSTED" : "GENERATED");
                }, args.toArray());
        all.sort(Comparator
                .comparing(StatementItem::getPeriod).reversed()
                .thenComparingInt(s -> PARTY_ORDER.indexOf(s.getPartyType()))
                .thenComparing(StatementItem::getPartyId));
        return all;
    }

    private static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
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
}
