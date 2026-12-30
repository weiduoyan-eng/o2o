package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.LedgerItem;
import com.o2o.trade.dto.LedgerPageResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * GET /api/v1/settlements/ledger · 清分流水明细查询。
 * 按订单快照固化的 20:5:75 比例记账结果，不因后续规则调整而改变历史流水；
 * 支持 partyType / partyId / 账期区间筛选与分页，最早与最晚账期用于前端快捷筛选。
 */
@Service
public class SettlementLedgerService {

    private static final Set<String> PARTY_TYPES = Set.of("WAREHOUSE", "MARKET", "HQ");
    private static final DateTimeFormatter PERIOD_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final JdbcTemplate jdbc;

    public SettlementLedgerService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public LedgerPageResponse query(String partyType, String partyId, String periodStart,
                                    String periodEnd, Integer page, Integer pageSize) {
        int pageNo = page == null ? 1 : page;
        int size = pageSize == null ? 20 : pageSize;
        if (pageNo < 1 || size < 1 || size > 100) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "page >= 1 and 1 <= pageSize <= 100");
        }
        String type = clean(partyType);
        if (!type.isEmpty() && !PARTY_TYPES.contains(type)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid partyType: " + type);
        }
        String id = clean(partyId);
        String start = clean(periodStart);
        String end = clean(periodEnd);
        if (!start.isEmpty() && !isValidPeriod(start)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid periodStart (expected yyyy-MM): " + start);
        }
        if (!end.isEmpty() && !isValidPeriod(end)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid periodEnd (expected yyyy-MM): " + end);
        }
        if (!start.isEmpty() && !end.isEmpty() && start.compareTo(end) > 0) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "periodStart must not be later than periodEnd");
        }

        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (!type.isEmpty()) {
            where.append(" AND party_type = ?");
            args.add(type);
        }
        if (!id.isEmpty()) {
            where.append(" AND party_id = ?");
            args.add(id);
        }
        if (!start.isEmpty()) {
            where.append(" AND period >= ?");
            args.add(start);
        }
        if (!end.isEmpty()) {
            where.append(" AND period <= ?");
            args.add(end);
        }

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM t_settlement_ledger" + where, Long.class, args.toArray());
        long totalCount = total == null ? 0L : total;
        long offset = (long)(pageNo - 1) * size;
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add(offset);
        String sql = "SELECT order_no, party_type, party_id, ratio, amount, reversed_amount, status, period, created_at "
                + "FROM t_settlement_ledger" + where + " ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?";
        List<LedgerItem> list = jdbc.query(sql, (rs, n) -> {
            Timestamp ts = rs.getTimestamp("created_at");
            BigDecimal ratio = rs.getBigDecimal("ratio");
            return new LedgerItem(rs.getString("order_no"), rs.getString("party_type"),
                    rs.getString("party_id"), ratio == null ? null : ratio.stripTrailingZeros(),
                    rs.getBigDecimal("amount").setScale(2).toPlainString(),
                    rs.getBigDecimal("reversed_amount").setScale(2).toPlainString(),
                    rs.getString("status"), rs.getString("period"),
                    ts == null ? null : ts.toLocalDateTime().format(TIME_FMT));
        }, pageArgs.toArray());
        return new LedgerPageResponse(totalCount, list);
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
