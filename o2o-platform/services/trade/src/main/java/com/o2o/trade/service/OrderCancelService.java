package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.CancelOrderResponse;
import com.o2o.trade.job.OrderExpireJob;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户取消订单：仅 PENDING_PAY / WAIT_ACCEPT 可取消，超时先走自动关单并释放预占。
 */
@Service
public class OrderCancelService {

    private final JdbcTemplate jdbc;
    private final OrderCancelTxService cancelTx;
    private final OrderExpireJob orderExpireJob;

    public OrderCancelService(JdbcTemplate jdbc, OrderCancelTxService cancelTx, OrderExpireJob orderExpireJob) {
        this.jdbc = jdbc;
        this.cancelTx = cancelTx;
        this.orderExpireJob = orderExpireJob;
    }

    public CancelOrderResponse cancel(String orderNo, String reason, String userId) {
        if (userId == null || userId.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "login required");
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String no = orderNo.trim();
        List<OrderRow> rows = jdbc.query(
                "SELECT status, pay_expire_at FROM t_order WHERE order_no = ? AND user_id = ?",
                (rs, n) -> new OrderRow(rs.getString("status"), rs.getTimestamp("pay_expire_at")),
                no, userId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        OrderRow order = rows.get(0);
        if ("PENDING_PAY".equals(order.status())
                && order.payExpireAt() != null && !order.payExpireAt().toLocalDateTime().isAfter(LocalDateTime.now())) {
            orderExpireJob.releaseExpiredOrders();
            throw new BizException(ErrorCode.ORDER_TIMEOUT_CLOSED,
                    "ORDER_TIMEOUT_CLOSED: pay expired, order cancelled and stock released");
        }
        if (!"PENDING_PAY".equals(order.status()) && !"WAIT_ACCEPT".equals(order.status())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "only PENDING_PAY / WAIT_ACCEPT orders can be cancelled, current: " + order.status());
        }

        cancelTx.cancelAndRelease(no, userId, reason);
        return new CancelOrderResponse(no, "CANCELLED", true);
    }

    private record OrderRow(String status, Timestamp payExpireAt) {}
}
