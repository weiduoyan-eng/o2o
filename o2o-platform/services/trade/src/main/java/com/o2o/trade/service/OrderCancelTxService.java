package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 取消订单的事务部分：条件更新状态守卫 + 原子释放库存预占 + 关闭支付单。
 */
@Service
public class OrderCancelTxService {

    private final JdbcTemplate jdbc;
    private final StatusLogRecorder statusLogRecorder;

    public OrderCancelTxService(JdbcTemplate jdbc, StatusLogRecorder statusLogRecorder) {
        this.jdbc = jdbc;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Transactional
    public void cancelAndRelease(String orderNo, String userId, String reason) {
        String cancelReason = (reason == null || reason.isBlank()) ? "USER_CANCELLED" : reason.trim();
        String previousStatus = statusLogRecorder.statusOf(orderNo);
        int updated = jdbc.update(
                "UPDATE t_order SET status = 'CANCELLED', cancel_reason = ? "
                        + "WHERE order_no = ? AND user_id = ? AND status = 'PENDING_PAY'",
                cancelReason, orderNo, userId);
        if (updated != 1) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "order cannot be cancelled");
        }

        release(orderNo);
        statusLogRecorder.record(orderNo,previousStatus,"CANCELLED","USER","用户取消订单: "+cancelReason);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public boolean expire(String orderNo) {
        int updated = jdbc.update("UPDATE t_order SET status='CANCELLED',cancel_reason='PAY_TIMEOUT' "
                + "WHERE order_no=? AND status='PENDING_PAY' AND pay_expire_at<=CURRENT_TIMESTAMP",orderNo);
        if (updated==0) return false;
        release(orderNo);
        statusLogRecorder.record(orderNo,"PENDING_PAY","CANCELLED","SYSTEM","支付超时自动关单");
        return true;
    }

    private void release(String orderNo) {
        Long warehouseId = jdbc.queryForObject(
                "SELECT warehouse_id FROM t_order WHERE order_no = ?", Long.class, orderNo);
        List<Reservation> reservations = jdbc.query(
                "SELECT sku_id, qty FROM t_inventory_reservation WHERE order_no = ? AND status = 'RESERVED' ORDER BY sku_id FOR UPDATE",
                (rs, n) -> new Reservation(rs.getString("sku_id"), rs.getInt("qty")),
                orderNo);
        for (Reservation r : reservations) {
            int released = jdbc.update(
                    "UPDATE t_inventory SET available = available + ?, locked = locked - ?, version = version + 1 "
                            + "WHERE warehouse_id = ? AND sku_id = ? AND locked >= ?",
                    r.qty(), r.qty(), warehouseId, r.skuId(), r.qty());
            if (released != 1) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "failed to release inventory reservation");
            }
        }
        jdbc.update("UPDATE t_inventory_reservation SET status = 'RELEASED' "
                + "WHERE order_no = ? AND status = 'RESERVED'", orderNo);
        jdbc.update("UPDATE t_payment SET status = 'CLOSED', updated_at = ? "
                + "WHERE order_no = ? AND status = 'INIT'", Timestamp.valueOf(LocalDateTime.now()), orderNo);
    }

    private record Reservation(String skuId, int qty) {}
}
