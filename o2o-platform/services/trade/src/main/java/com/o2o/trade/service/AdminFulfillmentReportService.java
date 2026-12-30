package com.o2o.trade.service;

import com.o2o.trade.dto.FulfillmentReportResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 履约报表（超时率 / 外呼次数 / 运力切换）：基于 t_order / t_order_status_log /
 * t_delivery / t_delivery_escalation_log 实时聚合，只读查询。
 *
 * <p>口径：
 * <ul>
 *   <li>totalOrders：有效订单（排除 PENDING_PAY、CANCELLED），与看板总览一致</li>
 *   <li>timeoutRate：履约超时订单数 / totalOrders，超时包含仓库接单超时（&gt;30min）、
 *       配送 ETA 超时、配送超时治理（加价或运力切换）、升级外呼动作、已完成订单 SLA 超时（&gt;45min）</li>
 *   <li>voiceCallCount：t_delivery_escalation_log 的治理外呼 + t_voice_call 的主动外呼（去重）</li>
 *   <li>providerSwitchCount：t_delivery_escalation_log 中 action = SWITCH_PROVIDER 且首尾运力不同的次数</li>
 *   <li>avgAcceptSeconds：状态日志 WAIT_ACCEPT → PICKING 的平均耗时（秒，四舍五入取整）</li>
 * </ul>
 */
@Service
public class AdminFulfillmentReportService {

    private static final long ACCEPT_TIMEOUT_MINUTES = 30;
    private static final long FULFILL_SLA_MINUTES = 45;

    private final JdbcTemplate jdbc;

    public AdminFulfillmentReportService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public FulfillmentReportResponse report() {
        LocalDateTime now = LocalDateTime.now();
        List<OrderRow> orders = jdbc.query(
                "SELECT order_no, status, created_at FROM t_order "
                        + "WHERE status NOT IN ('PENDING_PAY','CANCELLED')",
                (rs, n) -> new OrderRow(rs.getString("order_no"), rs.getString("status"), ts(rs.getObject("created_at"))));

        Map<String, DeliveryStat> deliveries = new HashMap<>();
        jdbc.query("SELECT order_no, MAX(attempts) AS max_attempts, MAX(tip_amount) AS max_tip, "
                        + "MIN(eta_at) AS min_eta FROM t_delivery GROUP BY order_no",
                (RowCallbackHandler) rs -> {
                    BigDecimal tip = rs.getBigDecimal("max_tip");
                    deliveries.put(rs.getString("order_no"), new DeliveryStat(
                            rs.getInt("max_attempts"),
                            tip == null ? BigDecimal.ZERO : tip,
                            ts(rs.getObject("min_eta"))));
                });

        // 统一按订单读取状态日志，用于计算平均接单秒数与完成耗时 SLA
        Map<String, List<StatusEvent>> logsByOrder = new HashMap<>();
        jdbc.query("SELECT order_no, from_status, to_status, created_at "
                        + "FROM t_order_status_log ORDER BY order_no, id",
                (RowCallbackHandler) rs -> logsByOrder.computeIfAbsent(rs.getString("order_no"), k -> new ArrayList<>())
                        .add(new StatusEvent(rs.getString("from_status"), rs.getString("to_status"),
                                ts(rs.getObject("created_at")))));

        int voiceCallCount = 0;
        int providerSwitchCount = 0;
        Set<String> escalatedOrders = new HashSet<>();
        List<EscalationRow> escalations = jdbc.query(
                "SELECT order_no, action, provider_before, provider_after, remark FROM t_delivery_escalation_log",
                (rs, n) -> new EscalationRow(rs.getString("order_no"), rs.getString("action"),
                        rs.getString("provider_before"), rs.getString("provider_after"), rs.getString("remark")));
        for (EscalationRow row : escalations) {
            if ("VOICE_CALL".equals(row.action())
                    && (row.remark() == null || !row.remark().startsWith("VOICE_CALL_API:"))) {
                voiceCallCount++;
            }
            if ("SWITCH_PROVIDER".equals(row.action())
                    && row.providerBefore() != null && row.providerAfter() != null
                    && !row.providerBefore().equals(row.providerAfter())) {
                providerSwitchCount++;
            }
            escalatedOrders.add(row.orderNo());
        }
        // 接口 52 发起的独立语音外呼统一计入 t_voice_call，避免与治理日志重复计数
        Integer voiceCallTotal = jdbc.queryForObject("SELECT COUNT(*) FROM t_voice_call", Integer.class);
        voiceCallCount += voiceCallTotal == null ? 0 : voiceCallTotal;

        int timeoutOrderCount = 0;
        for (OrderRow order : orders) {
            if (isTimeout(order, now, deliveries.get(order.orderNo()),
                    logsByOrder.get(order.orderNo()), escalatedOrders)) {
                timeoutOrderCount++;
            }
        }

        long totalAcceptSeconds = 0;
        int acceptSampleCount = 0;
        for (List<StatusEvent> events : logsByOrder.values()) {
            LocalDateTime waitAt = null;
            for (StatusEvent event : events) {
                if (event.createdAt() == null) continue;
                if ("WAIT_ACCEPT".equals(event.toStatus())) {
                    waitAt = event.createdAt();
                } else if ("PICKING".equals(event.toStatus())
                        && "WAIT_ACCEPT".equals(event.fromStatus()) && waitAt != null) {
                    long seconds = Math.max(0, Duration.between(waitAt, event.createdAt()).getSeconds());
                    totalAcceptSeconds += seconds;
                    acceptSampleCount++;
                    waitAt = null;
                }
            }
        }
        long avgAcceptSeconds = acceptSampleCount == 0 ? 0L
                : BigDecimal.valueOf((double) totalAcceptSeconds / acceptSampleCount)
                        .setScale(0, RoundingMode.HALF_UP).longValue();
        double timeoutRate = orders.isEmpty() ? 0.0
                : BigDecimal.valueOf((double) timeoutOrderCount / orders.size())
                        .setScale(3, RoundingMode.HALF_UP).doubleValue();

        return new FulfillmentReportResponse(orders.size(), timeoutRate,
                voiceCallCount, providerSwitchCount, avgAcceptSeconds,
                timeoutOrderCount, acceptSampleCount);
    }

    private boolean isTimeout(OrderRow order, LocalDateTime now, DeliveryStat delivery,
                              List<StatusEvent> events, Set<String> escalatedOrders) {
        String status = order.status();
        if ("WAIT_ACCEPT".equals(status) && order.createdAt() != null
                && order.createdAt().isBefore(now.minusMinutes(ACCEPT_TIMEOUT_MINUTES))) {
            return true;
        }
        if (delivery != null) {
            if (delivery.maxAttempts() > 1
                    || delivery.maxTip() != null && delivery.maxTip().compareTo(BigDecimal.ZERO) > 0) {
                return true;
            }
            if ("DELIVERING".equals(status) && delivery.minEta() != null
                    && delivery.minEta().isBefore(now)) {
                return true;
            }
        }
        if (escalatedOrders.contains(order.orderNo())) return true;
        if ("COMPLETED".equals(status) && events != null && order.createdAt() != null) {
            LocalDateTime completedAt = null;
            for (StatusEvent event : events) {
                if ("COMPLETED".equals(event.toStatus()) && event.createdAt() != null) {
                    completedAt = event.createdAt();
                }
            }
            if (completedAt != null
                    && Duration.between(order.createdAt(), completedAt).toMinutes() > FULFILL_SLA_MINUTES) {
                return true;
            }
        }
        return false;
    }

    private static LocalDateTime ts(Object value) {
        if (value instanceof LocalDateTime date) return date;
        return value instanceof Timestamp ts ? ts.toLocalDateTime() : null;
    }

    private record OrderRow(String orderNo, String status, LocalDateTime createdAt) {}
    private record DeliveryStat(int maxAttempts, BigDecimal maxTip, LocalDateTime minEta) {}
    private record StatusEvent(String fromStatus, String toStatus, LocalDateTime createdAt) {}
    private record EscalationRow(String orderNo, String action, String providerBefore, String providerAfter,
                                 String remark) {}
}
