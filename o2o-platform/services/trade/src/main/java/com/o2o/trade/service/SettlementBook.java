package com.o2o.trade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.SettlementMath;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class SettlementBook {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final MerchantShareChannel channel;

    public SettlementBook(JdbcTemplate jdbc, ObjectMapper mapper, MerchantShareChannel channel) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.channel=channel;
    }

    private record Entry(String party, BigDecimal ratio, BigDecimal amount, BigDecimal reversed,
                         String share, BigDecimal scheduled, BigDecimal returned, String ledgerStatus,
                         String rollbackStatus, String shareStatus) {}
    private record Order(BigDecimal paid, String snapshot, BigDecimal payments, BigDecimal refunds) {}

    private Order order(String no) {
        var orders = jdbc.query("SELECT o.pay_amount,s.split_ratio_json,"
                + "(SELECT SUM(amount) FROM t_payment WHERE order_no=o.order_no AND status='SUCCESS'),"
                + "(SELECT COALESCE(SUM(amount),0) FROM t_refund WHERE order_no=o.order_no AND status='REFUNDED') "
                + "FROM t_order o LEFT JOIN t_order_snapshot s ON s.order_no=o.order_no WHERE o.order_no=?",
                (rs,n) -> new Order(rs.getBigDecimal(1),rs.getString(2),rs.getBigDecimal(3),rs.getBigDecimal(4)),no);
        if (orders.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND);
        return orders.get(0);
    }

    private List<Entry> entries(String no) {
        return jdbc.query("SELECT l.party_type,l.ratio,l.amount,l.reversed_amount,p.share_no,p.amount,"
                + "COALESCE(r.amount,0),l.status,r.status,p.status FROM t_settlement_ledger l "
                + "LEFT JOIN t_profit_share p ON p.order_no=l.order_no AND p.party_type=l.party_type "
                + "LEFT JOIN t_profit_share_rollback r ON r.share_no=p.share_no AND r.order_no=l.order_no AND r.party_type=l.party_type "
                + "WHERE l.order_no=? ORDER BY l.party_type",
                (rs,n) -> new Entry(rs.getString(1),rs.getBigDecimal(2),rs.getBigDecimal(3),rs.getBigDecimal(4),
                        rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getString(8),rs.getString(9),rs.getString(10)),no);
    }

    private String validate(Order order, List<Entry> entries, BigDecimal refund) {
        if (order.payments==null || order.paid.compareTo(order.payments)!=0) return "PAYMENT_MISMATCH";
        if (entries.size()!=3 || entries.stream().map(Entry::party).distinct().count()!=3) return "MISSING_ENTRY";
        Map<String,BigDecimal> ratios;
        try { ratios = SettlementMath.snapshot(mapper,order.snapshot); }
        catch (BizException invalid) { return "INVALID_RATIO"; }
        var gross = SettlementMath.allocate(order.paid,ratios);
        if (refund.compareTo(order.paid)>0) return "EXCESS_REFUND";
        var reversed = SettlementMath.reverse(refund,ratios,gross);
        for (Entry e : entries) {
            if (!ratios.containsKey(e.party) || ratios.get(e.party).compareTo(e.ratio)!=0) return "RATIO_MISMATCH";
            if (gross.get(e.party).compareTo(e.amount)!=0) return "AMOUNT_MISMATCH";
            if (e.share==null || e.scheduled.compareTo(e.amount)!=0) return "SHARE_MISMATCH";
            if (e.returned.compareTo(e.reversed)!=0 || reversed.get(e.party).compareTo(e.reversed)!=0
                    || "FAILED".equals(e.rollbackStatus)) return "REFUND_MISMATCH";
            boolean full = e.amount.signum()>0 && e.amount.compareTo(e.reversed)==0;
            if (full!="ROLLBACKED".equals(e.ledgerStatus) || full!="ROLLBACKED".equals(e.shareStatus))
                return "STATUS_MISMATCH";
        }
        return "BALANCED";
    }

    @Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public String check(String no) {
        Order order = order(no);
        return validate(order,entries(no),order.refunds);
    }

    // The existing order state machine accepts one successful refund per order, including partial refunds.
    @Transactional
    public String reverse(String no, String refundNo) {
        var refunds = jdbc.query("SELECT amount,rollback_no FROM t_refund WHERE refund_no=? "
                        + "AND order_no=? AND status='REFUNDED' FOR UPDATE",
                (rs,n) -> new AbstractMap.SimpleEntry<>(rs.getBigDecimal(1),rs.getString(2)),refundNo,no);
        if (refunds.isEmpty()) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Refund not confirmed");
        var refund = refunds.get(0);
        if (refund.getValue()!=null) return refund.getValue();
        var entries = entries(no);
        if (entries.isEmpty()) {
            Integer completed = jdbc.queryForObject("SELECT COUNT(*) FROM t_order_status_log WHERE order_no=? AND to_status='COMPLETED'",Integer.class,no);
            if (completed!=null && completed>0) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Missing ledger");
            return null;
        }
        Order order = order(no);
        String validation = validate(order,entries,BigDecimal.ZERO);
        if (!"BALANCED".equals(validation)) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,validation);
        var ratios = SettlementMath.snapshot(mapper,order.snapshot);
        var amounts = SettlementMath.reverse(refund.getKey(),ratios,SettlementMath.allocate(order.paid,ratios));
        channel.returnFunds(no,refundNo,amounts);
        String first = null;
        for (Entry e : entries) {
            var amount = amounts.get(e.party);
            if (amount.signum()==0) continue;
            String id = BusinessNumber.next("RB");
            if (first==null) first=id;
            jdbc.update("INSERT INTO t_profit_share_rollback(id,rollback_no,share_no,order_no,refund_no,party_type,amount,status) "
                    + "VALUES(?,?,?,?,?,?,?,'ROLLBACKED')",BusinessNumber.nextId(),id,e.share,no,refundNo,e.party,amount);
            boolean full = amount.compareTo(e.amount)==0;
            int changed = jdbc.update("UPDATE t_settlement_ledger SET reversed_amount=?,status=? "
                    + "WHERE order_no=? AND party_type=? AND reversed_amount=0 AND amount>=?",
                    amount,full?"ROLLBACKED":e.ledgerStatus,no,e.party,amount);
            if (changed!=1) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Concurrent reversal");
            jdbc.update("UPDATE t_profit_share SET rollback_no=?,status=CASE WHEN amount=? THEN 'ROLLBACKED' ELSE status END "
                    + "WHERE share_no=?",id,amount,e.share);
        }
        jdbc.update("UPDATE t_refund SET rollback_no=? WHERE refund_no=?",first,refundNo);
        return first;
    }
}
