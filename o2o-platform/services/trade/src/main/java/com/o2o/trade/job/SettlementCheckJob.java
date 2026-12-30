package com.o2o.trade.job;

import com.o2o.trade.service.SettlementBook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.slf4j.LoggerFactory;

@Component
@ConditionalOnProperty(name="o2o.settlement.check.enabled",havingValue="true",matchIfMissing=true)
public class SettlementCheckJob {
    private final SettlementBook book;
    private final JdbcTemplate jdbc;
    private long cursor;

    public SettlementCheckJob(SettlementBook book, JdbcTemplate jdbc) {
        this.book=book;
        this.jdbc=jdbc;
    }

    @Scheduled(fixedDelayString="${o2o.settlement.check.scan-ms:60000}",initialDelay=2000)
    public void run() {
        record Row(long id,String no) {}
        var batch = jdbc.query("SELECT o.id,o.order_no FROM t_order o WHERE o.id>? AND (o.status='COMPLETED' "
                + "OR EXISTS (SELECT 1 FROM t_settlement_ledger l WHERE l.order_no=o.order_no) "
                + "OR EXISTS (SELECT 1 FROM t_order_status_log h WHERE h.order_no=o.order_no AND h.to_status='COMPLETED')) "
                + "ORDER BY o.id LIMIT 100", (rs,n) -> new Row(rs.getLong(1),rs.getString(2)),cursor);
        for (var row : batch) {
            try {
                String result=book.check(row.no);
                jdbc.update("INSERT INTO t_settlement_check(order_no,result,checked_at) VALUES(?,?,CURRENT_TIMESTAMP) "
                        + "ON DUPLICATE KEY UPDATE result=?,checked_at=CURRENT_TIMESTAMP",row.no,result,result);
            } catch (RuntimeException failure) {
                LoggerFactory.getLogger(getClass()).error("Reconciliation failed for {}", row.no,failure);
            }
        }
        cursor=batch.size()<100 ? 0 : batch.get(batch.size()-1).id;
    }
}
