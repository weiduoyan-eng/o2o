package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.DeliveryPolicy;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.DeliveryEscalateRequest;
import com.o2o.trade.dto.NotificationRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class DeliveryTimeoutService {
    private final JdbcTemplate jdbc;
    private final DeliveryPolicy policy;
    private final DeliveryEscalationService escalation;
    private final NotificationService notifications;
    private final String recipient;

    public DeliveryTimeoutService(JdbcTemplate jdbc, DeliveryPolicy policy, DeliveryEscalationService escalation,
            NotificationService notifications, @Value("${o2o.delivery.escalation.alert-user:HQ-0001}") String recipient) {
        this.jdbc = jdbc;
        this.policy = policy;
        this.escalation = escalation;
        this.notifications = notifications;
        this.recipient = recipient;
    }

    private record Dispatch(String order, String status, String provider, long age, String orderStatus) {}
    private static final Set<String> ACTIVE = Set.of("CREATED","WAIT_ACCEPT","ACCEPTED","PICKING","PICKED","WAIT_PICKUP","DELIVERING");
    private static final Set<String> OPEN = Set.of("WAIT_ACCEPT","PICKING","WAIT_PICKUP","DELIVERING");

    /** Lock both rows and use current reads, including when called inside a replay transaction. */
    @Transactional
    public List<String> check(String no, String onlyAction) {
        var rows = jdbc.query("SELECT d.order_no,d.status,d.provider,TIMESTAMPDIFF(SECOND,d.created_at,CURRENT_TIMESTAMP),o.status "
                        + "FROM t_delivery d JOIN t_order o ON o.order_no=d.order_no WHERE d.delivery_no=? FOR UPDATE",
                (rs,n) -> new Dispatch(rs.getString(1),rs.getString(2),rs.getString(3),rs.getLong(4),rs.getString(5)),no);
        if (rows.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND);
        var d = rows.get(0);
        if (!OPEN.contains(d.orderStatus) || !ACTIVE.contains(d.status)) return List.of();
        boolean waiting = "WAIT_ACCEPT".equals(d.orderStatus) && Set.of("CREATED","WAIT_ACCEPT").contains(d.status);
        var done = new HashSet<>(jdbc.query("SELECT action FROM t_delivery_escalation_log WHERE delivery_no=? FOR UPDATE",
                (rs,n) -> rs.getString(1),no));
        var due = policy.due(d.age,waiting,"PAOTUI-A".equals(d.provider),done);
        if (onlyAction != null) due.removeIf(a -> !onlyAction.equals(a));
        for (String action : due) {
            String key = "M03:" + no + ":" + action;
            if ("ALERT".equals(action)) {
                var message = new NotificationRequest();
                message.setUserId(recipient);
                message.setChannel("IN_APP");
                message.setTemplate("DELIVERY_OVERDUE");
                message.setParams(Map.of("title","配送超时告警","orderNo",d.order,"deliveryNo",no,
                        "content","订单 " + d.order + " 配送单 " + no + " 已超时未送达，请及时跟进。"));
                notifications.send(message,key);
                jdbc.update("INSERT INTO t_delivery_escalation_log "
                                + "(id,delivery_no,order_no,action,reason,idempotency_key,remark) "
                                + "VALUES (?,?,?,'ALERT','DELIVERY_TIMEOUT',?,?)",
                        BusinessNumber.nextId(),no,d.order,key,"IN_APP:" + recipient);
            } else {
                var req = new DeliveryEscalateRequest();
                req.setAction(action);
                req.setReason("VOICE_CALL".equals(action) ? "WAREHOUSE_TIMEOUT" : "RIDER_TIMEOUT");
                escalation.escalate(no,req,key,null);
            }
        }
        return due;
    }
}
