package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;

/** A successful acknowledgment requires a committed application of the signed event. */
final class CallbackOutcome {
    private CallbackOutcome() {}

    static void verify(JdbcTemplate jdbc, long id) {
        jdbc.queryForObject("SELECT status, reason FROM t_callback_log WHERE id = ?", (rs,n) -> {
            String reason = rs.getString("reason");
            if ("APPLIED".equals(rs.getString("status"))) return true;
            if ("AMOUNT_MISMATCH".equals(reason) || "ORDER_MISMATCH".equals(reason))
                throw new BizException(ErrorCode.INVALID_PARAMETER, reason);
            if (reason != null && reason.endsWith("NOT_FOUND"))
                throw new BizException(ErrorCode.NOT_FOUND, reason);
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, reason);
        }, id);
    }

    static void replay(JdbcTemplate jdbc, String key, String json) {
        var previous = jdbc.query("SELECT id, raw_json FROM t_callback_log WHERE idem_key = ?", (rs,n) -> {
            if (!json.equals(rs.getString("raw_json")))
                throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT, "Event payload changed");
            return rs.getLong("id");
        }, key);
        if (previous.isEmpty()) throw new BizException(ErrorCode.INTERNAL_ERROR);
        verify(jdbc, previous.get(0));
    }
}
