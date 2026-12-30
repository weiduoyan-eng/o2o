package com.o2o.trade.job;

import com.o2o.trade.service.StatusLogRecorder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 10 分钟未支付自动关单：释放预占库存并标记预占流水 RELEASED。
 * 超时时长由 o2o.order.pay-timeout-seconds 配置（默认 600 秒）。
 */
@Component
public class OrderExpireJob {

    private final JdbcTemplate jdbc;
    private final StatusLogRecorder statusLogRecorder;

    public OrderExpireJob(JdbcTemplate jdbc, StatusLogRecorder statusLogRecorder) {
        this.jdbc = jdbc;
        this.statusLogRecorder = statusLogRecorder;
    }

    @Scheduled(fixedDelay = 10000, initialDelay = 2000)
    @Transactional
    public void releaseExpiredOrders() {
        List<ExpiredOrder> expired = jdbc.query(
                "SELECT order_no, warehouse_id FROM t_order WHERE status = 'PENDING_PAY' AND pay_expire_at <= ?",
                (rs, n) -> new ExpiredOrder(rs.getString("order_no"), rs.getLong("warehouse_id")),
                Timestamp.valueOf(LocalDateTime.now()));
        for (ExpiredOrder order : expired) {
            List<Reservation> reservations = jdbc.query(
                    "SELECT sku_id, qty FROM t_inventory_reservation WHERE order_no = ? AND status = 'RESERVED'",
                    (rs, n) -> new Reservation(rs.getString("sku_id"), rs.getInt("qty")),
                    order.orderNo());
            for (Reservation r : reservations) {
                jdbc.update("UPDATE t_inventory SET available = available + ?, locked = locked - ?, version = version + 1 "
                                + "WHERE warehouse_id = ? AND sku_id = ? AND locked >= ?",
                        r.qty(), r.qty(), order.warehouseId(), r.skuId(), r.qty());
            }
            jdbc.update("UPDATE t_inventory_reservation SET status = 'RELEASED' "
                    + "WHERE order_no = ? AND status = 'RESERVED'", order.orderNo());
            int updated = jdbc.update("UPDATE t_order SET status = 'CANCELLED', cancel_reason = 'PAY_TIMEOUT' "
                    + "WHERE order_no = ? AND status = 'PENDING_PAY'", order.orderNo());
            if (updated == 1) {
                statusLogRecorder.record(order.orderNo(), "PENDING_PAY", "CANCELLED", "SYSTEM", "支付超时自动关单");
            }
        }
    }

    private record ExpiredOrder(String orderNo, long warehouseId) {}
    private record Reservation(String skuId, int qty) {}
}
