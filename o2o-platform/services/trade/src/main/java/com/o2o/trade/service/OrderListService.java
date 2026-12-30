package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.OrderData;
import com.o2o.trade.dto.OrderListResponse;
import com.o2o.trade.dto.SplitRatio;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 当前用户订单列表：按 user_id 隔离，支持状态筛选与分页，只读不修改订单状态。
 */
@Service
public class OrderListService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> VALID_STATUS = Set.of(
            "PENDING_PAY", "WAIT_ACCEPT", "PICKING", "WAIT_PICKUP", "DELIVERING",
            "COMPLETED", "CANCELLED", "REFUNDING", "REFUNDED");

    private final JdbcTemplate jdbc;

    public OrderListService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public OrderListResponse list(String userId, String status, int page, int pageSize) {
        if (userId == null || userId.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "login required");
        }
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "page >= 1 and pageSize in 1..100 are required");
        }
        if (status != null && !status.isBlank() && !VALID_STATUS.contains(status)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid order status: " + status);
        }
        String normalizedStatus = (status == null || status.isBlank()) ? null : status;

        StringBuilder where = new StringBuilder(" WHERE o.user_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(userId);
        if (normalizedStatus != null) {
            where.append(" AND o.status = ?");
            args.add(normalizedStatus);
        }

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM t_order o" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(pageSize);
        pageArgs.add((page - 1) * pageSize);

        List<OrderData> list = jdbc.query(
                "SELECT o.order_no, o.status, o.amount, o.delivery_fee, o.discount, o.pay_amount, o.pay_expire_at, "
                        + "s.snapshot_no FROM t_order o LEFT JOIN t_order_snapshot s ON s.order_no = o.order_no"
                        + where + " ORDER BY o.created_at DESC, o.id DESC LIMIT ? OFFSET ?",
                (rs, n) -> new OrderData(rs.getString("order_no"), rs.getString("status"),
                        money(rs.getBigDecimal("amount")), money(rs.getBigDecimal("delivery_fee")),
                        money(rs.getBigDecimal("discount")), money(rs.getBigDecimal("pay_amount")),
                        rs.getTimestamp("pay_expire_at") == null ? null
                                : rs.getTimestamp("pay_expire_at").toLocalDateTime().format(TS_FMT),
                        rs.getString("snapshot_no"), SplitRatio.FIXED),
                pageArgs.toArray());

        return new OrderListResponse(total == null ? 0 : total, list);
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
