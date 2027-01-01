package com.o2o.trade.job;

import com.o2o.trade.service.OrderCancelTxService;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Each order is claimed before inventory is released. One failed release does not roll back other orders. */
@Component
public class OrderExpireJob {
    private final JdbcTemplate jdbc;
    private final OrderCancelTxService cancellation;

    public OrderExpireJob(JdbcTemplate jdbc, OrderCancelTxService cancellation) {
        this.jdbc=jdbc;
        this.cancellation=cancellation;
    }

    @Scheduled(fixedDelay = 10000, initialDelay = 2000)
    public void releaseExpiredOrders() {
        var orders=jdbc.queryForList("SELECT order_no FROM t_order WHERE status='PENDING_PAY' "
                + "AND pay_expire_at<=CURRENT_TIMESTAMP ORDER BY pay_expire_at,order_no LIMIT 100",String.class);
        for (String order : orders) {
            try {
                cancellation.expire(order);
            } catch (RuntimeException ex) {
                LoggerFactory.getLogger(getClass()).error("Failed to expire order {}",order,ex);
            }
        }
    }
}
