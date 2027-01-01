package com.o2o.trade.job;

import com.o2o.trade.dto.ProfitShareExecuteRequest;
import com.o2o.trade.service.MerchantShareChannel;
import com.o2o.trade.service.ProfitShareService;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ProfitShareJob {
    private final JdbcTemplate jdbc;
    private final ProfitShareService shares;
    private final boolean enabled;
    private String cursor="";

    public ProfitShareJob(JdbcTemplate jdbc, ProfitShareService shares, MerchantShareChannel channel,
            @Value("${o2o.profit-share.auto-enabled:}") String configured) {
        this.jdbc=jdbc;
        this.shares=shares;
        enabled=configured.isBlank() ? channel.enabled() : Boolean.parseBoolean(configured);
    }

    @Scheduled(fixedDelayString="${o2o.profit-share.scan-ms:60000}",initialDelay=1500)
    public void run() {
        if (!enabled) return;
        var due=jdbc.queryForList("SELECT p.order_no FROM t_profit_share p JOIN t_order o ON o.order_no=p.order_no "
                + "WHERE p.party_type IN ('WAREHOUSE','MARKET') AND p.status='PENDING' AND o.status='COMPLETED' AND p.order_no>? "
                + "AND NOT EXISTS (SELECT 1 FROM t_profit_share_execution e WHERE e.order_no=p.order_no) "
                + "GROUP BY p.order_no HAVING MAX(p.trigger_at)<=CURRENT_TIMESTAMP ORDER BY p.order_no LIMIT 50",String.class,cursor);
        for (String order : due) {
            var request=new ProfitShareExecuteRequest();
            request.setOrderNo(order);
            try { shares.execute(request,"auto:"+order,false,null); }
            catch (RuntimeException problem) {
                LoggerFactory.getLogger(getClass()).warn("Automatic share submission failed for {}",order,problem);
            }
        }
        cursor=due.size()==50 ? due.get(due.size()-1) : "";
    }
}
