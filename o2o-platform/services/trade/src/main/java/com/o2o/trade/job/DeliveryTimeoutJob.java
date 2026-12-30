package com.o2o.trade.job;

import com.o2o.common.DeliveryPolicy;
import com.o2o.trade.service.DeliveryTimeoutService;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Collections;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="o2o.delivery.escalation.enabled", havingValue="true")
public class DeliveryTimeoutJob {
    private static final Logger log = LoggerFactory.getLogger(DeliveryTimeoutJob.class);
    private final JdbcTemplate jdbc;
    private final DeliveryPolicy policy;
    private final DeliveryTimeoutService service;
    private long cursor;

    public DeliveryTimeoutJob(JdbcTemplate jdbc, DeliveryPolicy policy, DeliveryTimeoutService service) {
        this.jdbc = jdbc;
        this.policy = policy;
        this.service = service;
    }

    private record Row(long id, String no, long age, boolean waiting, boolean primary) {}

    @Scheduled(fixedDelayString="${o2o.delivery.escalation.scan-ms:15000}")
    public void scan() {
        var rows = jdbc.query("SELECT d.id,d.delivery_no,TIMESTAMPDIFF(SECOND,d.created_at,CURRENT_TIMESTAMP),d.status,d.provider "
                + "FROM t_delivery d JOIN t_order o ON o.order_no=d.order_no "
                + "WHERE d.id>? AND o.status IN ('WAIT_ACCEPT','PICKING','WAIT_PICKUP','DELIVERING') "
                + "AND d.status IN ('CREATED','WAIT_ACCEPT','ACCEPTED','PICKING','PICKED','WAIT_PICKUP','DELIVERING') "
                + "ORDER BY d.id LIMIT 200",
                (rs,n) -> new Row(rs.getLong(1),rs.getString(2),rs.getLong(3),
                        Set.of("CREATED","WAIT_ACCEPT").contains(rs.getString(4)),
                        "PAOTUI-A".equals(rs.getString(5))),cursor);
        cursor = rows.size() < 200 ? 0 : rows.get(rows.size()-1).id;
        var pending = rows.stream().filter(r -> !policy.due(r.age,r.waiting,r.primary,Set.of()).isEmpty()).toList();
        if (pending.isEmpty()) return;
        // Skip completed work without relocking every overdue delivery on each tick.
        // The transactional service rechecks both state and history after locking.
        var done = new HashMap<String,Set<String>>();
        String placeholders = String.join(",", Collections.nCopies(pending.size(), "?"));
        jdbc.query("SELECT delivery_no,action FROM t_delivery_escalation_log WHERE delivery_no IN (" + placeholders + ")",
                (RowCallbackHandler) rs -> done.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getString(2)),
                pending.stream().map(Row::no).toArray());
        for (var row : pending) {
            for (String action : policy.due(row.age,row.waiting,row.primary,done.getOrDefault(row.no,Set.of()))) {
                try {
                    // Separate transactions keep a failed phone call from suppressing a late-delivery alert.
                    service.check(row.no,action);
                } catch (RuntimeException failure) {
                    log.warn("Delivery {} action {} failed, will retry on next scan",row.no,action,failure);
                }
            }
        }
    }
}
