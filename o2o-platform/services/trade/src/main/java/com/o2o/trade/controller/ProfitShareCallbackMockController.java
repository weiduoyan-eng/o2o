package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 开发态只读探针：查看 V2 分账回调后的分账单、清分流水、回调日志与人工处理队列。
 * 生产设置 o2o.mock.enabled=false 关闭。
 */
@RestController
@RequestMapping("/mock")
@ConditionalOnProperty(name = "o2o.mock.enabled", havingValue = "true", matchIfMissing = true)
public class ProfitShareCallbackMockController {

    private final JdbcTemplate jdbc;

    public ProfitShareCallbackMockController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/profit-share-callback-state")
    public ApiResponse<Map<String, Object>> state() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("executions", jdbc.queryForList(
                "SELECT order_no, share_no, status, receivers_json, created_at "
                        + "FROM t_profit_share_execution ORDER BY id DESC LIMIT 5"));
        data.put("shares", jdbc.queryForList(
                "SELECT share_no, order_no, party_type, amount, status, callback_status, callback_at, rollback_no "
                        + "FROM t_profit_share ORDER BY id DESC LIMIT 10"));
        data.put("rollbacks", jdbc.queryForList(
                "SELECT rollback_no, share_no, order_no, refund_no, party_type, amount, status "
                        + "FROM t_profit_share_rollback ORDER BY id DESC LIMIT 10"));
        data.put("ledger", jdbc.queryForList(
                "SELECT order_no, party_type, party_id, amount, status, period "
                        + "FROM t_settlement_ledger ORDER BY id DESC LIMIT 10"));
        data.put("callbacks", jdbc.queryForList(
                "SELECT id, callback_type, idem_key, share_no, order_no, result, status, reason, created_at "
                        + "FROM t_callback_log WHERE callback_type = 'PROFIT_SHARE' ORDER BY id DESC LIMIT 10"));
        data.put("manualQueue", jdbc.queryForList(
                "SELECT queue_no, alert_type, biz_type, biz_no, order_no, reason, status, created_at "
                        + "FROM t_manual_review_queue ORDER BY id DESC LIMIT 10"));
        data.put("alerts", jdbc.queryForList(
                "SELECT alert_type, title, content, biz_no, order_no, status, created_at "
                        + "FROM t_alert_message ORDER BY id DESC LIMIT 10"));
        return ApiResponse.ok(data);
    }
}
