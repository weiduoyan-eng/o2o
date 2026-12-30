package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.StatusLogResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 订单状态机流转日志查询（审计）：仅 HQ 可调用，按时间正序返回前置/后置状态、操作人与备注。
 */
@Service
public class StatusLogService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final JdbcTemplate jdbc;

    public StatusLogService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public StatusLogResponse query(String orderNo) {
        if (orderNo == null || orderNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String no = orderNo.trim();
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_order WHERE order_no = ?", Integer.class, no);
        if (exists == null || exists == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        List<StatusLogResponse.Item> items = new ArrayList<>();
        RowMapper<StatusLogResponse.Item> mapper = (rs, n) -> {
            Timestamp ts = rs.getTimestamp("created_at");
            return new StatusLogResponse.Item(
                    rs.getString("from_status"),
                    rs.getString("to_status"),
                    rs.getString("operator"),
                    rs.getString("remark"),
                    ts == null ? null : ts.toLocalDateTime().format(TS_FMT));
        };
        items.addAll(jdbc.query("SELECT from_status, to_status, operator, remark, created_at FROM t_order_status_log "
                        + "WHERE order_no = ? ORDER BY created_at ASC, id ASC", mapper, no));
        return new StatusLogResponse(items.size(), items);
    }
}
