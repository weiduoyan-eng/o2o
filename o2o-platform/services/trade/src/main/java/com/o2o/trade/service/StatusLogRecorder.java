package com.o2o.trade.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;


/**
 * 订单状态机流转日志写入器：与订单状态变更处于同一事务，保证审计记录与状态一致。
 */
@Service
public class StatusLogRecorder {

    private final JdbcTemplate jdbc;

    public StatusLogRecorder(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String statusOf(String orderNo) {
        return jdbc.queryForObject("SELECT status FROM t_order WHERE order_no = ?", String.class, orderNo);
    }

    public void record(String orderNo, String fromStatus, String toStatus, String operator, String remark) {
        jdbc.update("INSERT INTO t_order_status_log (id, order_no, from_status, to_status, operator, remark, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                BusinessNumber.nextId(), orderNo, fromStatus, toStatus,
                operator == null || operator.isBlank() ? "SYSTEM" : operator, remark);
    }
}
