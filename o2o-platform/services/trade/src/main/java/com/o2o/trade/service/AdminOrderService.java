package com.o2o.trade.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.AdminOrderPageResponse;
import com.o2o.trade.dto.SplitRatio;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 后台订单监控列表：全量订单多条件筛选、分页、仓角色归属隔离、异常标记与状态分布。
 * 只读查询，不修改订单状态。
 */
@Service
public class AdminOrderService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final Set<String> VALID_STATUS = Set.of(
            "PENDING_PAY", "WAIT_ACCEPT", "PICKING", "WAIT_PICKUP", "DELIVERING",
            "COMPLETED", "CANCELLED", "REFUNDING", "REFUNDED");
    private static final List<String> STATUS_ORDER = List.of(
            "PENDING_PAY", "WAIT_ACCEPT", "PICKING", "WAIT_PICKUP", "DELIVERING",
            "COMPLETED", "CANCELLED", "REFUNDING", "REFUNDED");

    private static final String EXCEPTION_CONDITION = "("
            + " o.status IN ('REFUNDING','REFUNDED','CANCELLED')"
            + " OR (o.status = 'PENDING_PAY' AND o.pay_expire_at < ?)"
            + " OR (o.status = 'WAIT_ACCEPT' AND o.created_at < ?)"
            + " OR EXISTS (SELECT 1 FROM t_manual_review_queue mr WHERE mr.order_no = o.order_no AND mr.status = 'PENDING')"
            + " OR EXISTS (SELECT 1 FROM t_delivery d WHERE d.order_no = o.order_no AND (d.attempts > 1 OR d.tip_amount > 0))"
            + " OR EXISTS (SELECT 1 FROM t_delivery d2 WHERE d2.order_no = o.order_no AND d2.eta_at < ? AND o.status = 'DELIVERING')"
            + ")";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public AdminOrderService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public AdminOrderPageResponse list(int page, int pageSize, String status, String warehouseId,
                                       String startTime, String endTime, Boolean exceptionOnly) {
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "page >= 1 and pageSize in 1..100 are required");
        }
        String normalizedStatus = null;
        if (status != null && !status.isBlank()) {
            normalizedStatus = status.trim().toUpperCase();
            if (!VALID_STATUS.contains(normalizedStatus)) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid order status: " + status);
            }
        }
        Long parsedWarehouseId = null;
        if (warehouseId != null && !warehouseId.isBlank()) {
            try {
                parsedWarehouseId = Long.parseLong(warehouseId.trim());
                if (parsedWarehouseId <= 0) throw new NumberFormatException("non-positive");
            } catch (NumberFormatException e) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid warehouseId: " + warehouseId);
            }
        }
        LocalDateTime start = parseTime(startTime, true);
        LocalDateTime end = parseTime(endTime, false);
        if (start != null && end != null && start.isAfter(end)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "startTime must not be after endTime");
        }
        boolean onlyException = Boolean.TRUE.equals(exceptionOnly);

        // WAREHOUSE 角色仅可查看所属仓库的订单
        List<Long> ownedWarehouseIds = null;
        UserContext.CurrentUser current = UserContext.get();
        if (current != null && current.role() == Role.WAREHOUSE) {
            ownedWarehouseIds = jdbc.query(
                    "SELECT id FROM t_warehouse WHERE owner_id = ? AND deleted = 0",
                    (rs, n) -> rs.getLong("id"), current.userId());
            if (parsedWarehouseId != null && !ownedWarehouseIds.contains(parsedWarehouseId)) {
                throw new BizException(ErrorCode.FORBIDDEN, "warehouse does not belong to current user");
            }
        }
        if (ownedWarehouseIds != null && ownedWarehouseIds.isEmpty()) {
            return new AdminOrderPageResponse(0, 0, emptyByStatus(), List.of());
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime acceptThreshold = now.minusMinutes(30);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (ownedWarehouseIds != null) {
            where.append(" AND o.warehouse_id IN (")
                    .append(String.join(",", Collections.nCopies(ownedWarehouseIds.size(), "?"))).append(")");
            args.addAll(ownedWarehouseIds);
        }
        if (parsedWarehouseId != null) {
            where.append(" AND o.warehouse_id = ?");
            args.add(parsedWarehouseId);
        }
        if (normalizedStatus != null) {
            where.append(" AND o.status = ?");
            args.add(normalizedStatus);
        }
        if (start != null) {
            where.append(" AND o.created_at >= ?");
            args.add(start);
        }
        if (end != null) {
            where.append(" AND o.created_at <= ?");
            args.add(end);
        }
        if (onlyException) {
            where.append(" AND ").append(EXCEPTION_CONDITION);
            args.add(now);
            args.add(acceptThreshold);
            args.add(now);
        }
        String whereSql = where.toString();

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM t_order o" + whereSql, Long.class, args.toArray());
        long totalCount = total == null ? 0 : total;

        Map<String, Integer> byStatus = new LinkedHashMap<>();
        for (String s : STATUS_ORDER) byStatus.put(s, 0);
        if (totalCount > 0) {
            List<Map<String, Object>> statusRows = jdbc.queryForList(
                    "SELECT o.status, COUNT(*) AS cnt FROM t_order o" + whereSql + " GROUP BY o.status",
                    args.toArray());
            for (Map<String, Object> row : statusRows) {
                String s = str(row.get("status"));
                if (s != null) byStatus.put(s, ((Number) row.get("cnt")).intValue());
            }
        }

        List<Object> exceptionArgs = new ArrayList<>(args);
        exceptionArgs.add(now);
        exceptionArgs.add(acceptThreshold);
        exceptionArgs.add(now);
        Long exceptionCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_order o" + whereSql + " AND " + EXCEPTION_CONDITION,
                Long.class, exceptionArgs.toArray());
        int exceptions = exceptionCount == null ? 0 : exceptionCount.intValue();

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(pageSize);
        pageArgs.add((page - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT o.order_no, o.user_id, o.warehouse_id, o.status, o.amount, o.delivery_fee, o.discount, "
                        + "o.pay_amount, o.pay_expire_at, o.paid_at, o.completed_at, o.address_json, o.created_at, "
                        + "s.snapshot_no, s.split_ratio_json "
                        + "FROM t_order o LEFT JOIN t_order_snapshot s ON s.order_no = o.order_no"
                        + whereSql + " ORDER BY o.created_at DESC, o.id DESC LIMIT ? OFFSET ?",
                pageArgs.toArray());

        List<String> orderNos = rows.stream().map(r -> str(r.get("order_no"))).toList();
        Map<String, String> warehouseNames = loadWarehouseNames();
        Map<String, DeliveryInfo> deliveries = loadDeliveries(orderNos);
        Map<String, RefundInfo> refunds = loadRefunds(orderNos);
        Map<String, Integer> pendingReviews = loadPendingReviews(orderNos);
        Map<String, int[]> itemStats = loadItemStats(orderNos);

        List<AdminOrderPageResponse.AdminOrderItem> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String orderNo = str(row.get("order_no"));
            String rowStatus = str(row.get("status"));
            String warehouseIdStr = str(row.get("warehouse_id"));
            LocalDateTime createdAt = ts(row.get("created_at"));
            LocalDateTime payExpireAt = ts(row.get("pay_expire_at"));
            LocalDateTime etaAt = deliveries.containsKey(orderNo) ? deliveries.get(orderNo).etaAt : null;
            DeliveryInfo delivery = deliveries.get(orderNo);
            RefundInfo refund = refunds.get(orderNo);
            int reviewCount = pendingReviews.getOrDefault(orderNo, 0);
            int[] stats = itemStats.getOrDefault(orderNo, new int[]{0, 0});

            ExceptionFlag flag = detectException(rowStatus, payExpireAt, createdAt, etaAt, reviewCount,
                    delivery, now, acceptThreshold);
            AddressInfo address = parseAddress(str(row.get("address_json")));

            list.add(new AdminOrderPageResponse.AdminOrderItem(
                    orderNo,
                    rowStatus,
                    statusText(rowStatus),
                    money(row.get("amount")),
                    money(row.get("delivery_fee")),
                    money(row.get("discount")),
                    money(row.get("pay_amount")),
                    format(payExpireAt),
                    str(row.get("snapshot_no")),
                    splitRatio(str(row.get("split_ratio_json"))),
                    str(row.get("user_id")),
                    warehouseIdStr,
                    warehouseNames.get(warehouseIdStr),
                    format(createdAt),
                    format(ts(row.get("paid_at"))),
                    format(ts(row.get("completed_at"))),
                    address.receiver,
                    address.phoneMasked,
                    stats[0],
                    stats[1],
                    delivery == null ? null : delivery.deliveryNo,
                    delivery == null ? null : delivery.status,
                    delivery == null ? null : delivery.provider,
                    refund == null ? null : refund.refundNo,
                    refund == null ? null : refund.status,
                    reviewCount,
                    flag.exception,
                    flag.reason));
        }
        return new AdminOrderPageResponse(totalCount, exceptions, byStatus, list);
    }

    private record ExceptionFlag(boolean exception, String reason) {}
    private record DeliveryInfo(String deliveryNo, String status, String provider, int attempts,
                                BigDecimal tipAmount, LocalDateTime etaAt) {}
    private record RefundInfo(String refundNo, String status) {}
    private record AddressInfo(String receiver, String phoneMasked) {}

    private static ExceptionFlag detectException(String status, LocalDateTime payExpireAt,
                                                 LocalDateTime createdAt, LocalDateTime etaAt,
                                                 int reviewCount, DeliveryInfo delivery,
                                                 LocalDateTime now, LocalDateTime acceptThreshold) {
        if ("PENDING_PAY".equals(status) && payExpireAt != null && payExpireAt.isBefore(now)) {
            return new ExceptionFlag(true, "支付超时未付款");
        }
        if ("REFUNDING".equals(status)) return new ExceptionFlag(true, "退款仲裁中");
        if ("REFUNDED".equals(status)) return new ExceptionFlag(true, "已退款");
        if ("CANCELLED".equals(status)) return new ExceptionFlag(true, "已取消");
        if (reviewCount > 0) return new ExceptionFlag(true, "人工处理队列待处理");
        if (delivery != null && (delivery.attempts > 1
                || (delivery.tipAmount != null && delivery.tipAmount.compareTo(BigDecimal.ZERO) > 0))) {
            return new ExceptionFlag(true, "配送超时治理/运力切换");
        }
        if ("WAIT_ACCEPT".equals(status) && createdAt != null && createdAt.isBefore(acceptThreshold)) {
            return new ExceptionFlag(true, "仓库接单超时");
        }
        if ("DELIVERING".equals(status) && etaAt != null && etaAt.isBefore(now)) {
            return new ExceptionFlag(true, "配送超时");
        }
        return new ExceptionFlag(false, null);
    }

    private Map<String, String> loadWarehouseNames() {
        Map<String, String> map = new LinkedHashMap<>();
        jdbc.query("SELECT id, name FROM t_warehouse WHERE deleted = 0", rs -> {
            map.put(String.valueOf(rs.getLong("id")), rs.getString("name"));
        });
        return map;
    }

    private Map<String, DeliveryInfo> loadDeliveries(List<String> orderNos) {
        if (orderNos.isEmpty()) return Map.of();
        Map<String, DeliveryInfo> map = new LinkedHashMap<>();
        jdbc.query("SELECT delivery_no, order_no, provider, status, attempts, tip_amount, eta_at "
                        + "FROM t_delivery WHERE order_no IN (" + placeholders(orderNos.size())
                        + ") ORDER BY id ASC",
                ps -> {
                    for (int i = 0; i < orderNos.size(); i++) ps.setString(i + 1, orderNos.get(i));
                },
                (RowCallbackHandler) rs -> map.put(rs.getString("order_no"), new DeliveryInfo(
                        rs.getString("delivery_no"), rs.getString("status"), rs.getString("provider"),
                        rs.getInt("attempts"), rs.getBigDecimal("tip_amount"), ts(rs.getObject("eta_at")))));
        return map;
    }

    private Map<String, RefundInfo> loadRefunds(List<String> orderNos) {
        if (orderNos.isEmpty()) return Map.of();
        Map<String, RefundInfo> map = new LinkedHashMap<>();
        jdbc.query("SELECT refund_no, order_no, status FROM t_refund WHERE order_no IN ("
                        + placeholders(orderNos.size()) + ") ORDER BY id ASC",
                ps -> {
                    for (int i = 0; i < orderNos.size(); i++) ps.setString(i + 1, orderNos.get(i));
                },
                (RowCallbackHandler) rs -> map.put(rs.getString("order_no"),
                        new RefundInfo(rs.getString("refund_no"), rs.getString("status"))));
        return map;
    }

    private Map<String, Integer> loadPendingReviews(List<String> orderNos) {
        if (orderNos.isEmpty()) return Map.of();
        Map<String, Integer> map = new LinkedHashMap<>();
        jdbc.query("SELECT order_no, COUNT(*) AS cnt FROM t_manual_review_queue "
                        + "WHERE status = 'PENDING' AND order_no IN (" + placeholders(orderNos.size())
                        + ") GROUP BY order_no",
                ps -> {
                    for (int i = 0; i < orderNos.size(); i++) ps.setString(i + 1, orderNos.get(i));
                },
                (RowCallbackHandler) rs -> map.put(rs.getString("order_no"), rs.getInt("cnt")));
        return map;
    }

    private Map<String, int[]> loadItemStats(List<String> orderNos) {
        if (orderNos.isEmpty()) return Map.of();
        Map<String, int[]> map = new LinkedHashMap<>();
        jdbc.query("SELECT order_no, COUNT(*) AS sku_cnt, COALESCE(SUM(qty), 0) AS item_qty "
                        + "FROM t_order_item WHERE order_no IN (" + placeholders(orderNos.size())
                        + ") GROUP BY order_no",
                ps -> {
                    for (int i = 0; i < orderNos.size(); i++) ps.setString(i + 1, orderNos.get(i));
                },
                (RowCallbackHandler) rs -> map.put(rs.getString("order_no"),
                        new int[]{rs.getInt("sku_cnt"), rs.getInt("item_qty")}));
        return map;
    }

    private static String placeholders(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    private LocalDateTime parseTime(String value, boolean start) {
        if (value == null || value.isBlank()) return null;
        String text = value.trim();
        try {
            if (text.length() == 10) {
                LocalDate date = LocalDate.parse(text, DATE_FMT);
                return start ? date.atStartOfDay() : date.atTime(LocalTime.MAX);
            }
            return LocalDateTime.parse(text, TS_FMT);
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER,
                    "invalid time format (expected yyyy-MM-dd or yyyy-MM-dd HH:mm:ss): " + value);
        }
    }

    private AddressInfo parseAddress(String json) {
        if (json == null || json.isBlank()) return new AddressInfo(null, null);
        try {
            JsonNode node = objectMapper.readTree(json);
            String receiver = text(node.get("receiver"));
            String phone = text(node.get("phone"));
            return new AddressInfo(receiver, maskPhone(phone));
        } catch (Exception e) {
            return new AddressInfo(null, null);
        }
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return null;
        if (phone.contains("*")) return phone;
        if (phone.length() >= 7) return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
        return phone;
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    private SplitRatio splitRatio(String json) {
        if (json == null || json.isBlank()) return SplitRatio.FIXED;
        try {
            JsonNode node = objectMapper.readTree(json);
            return new SplitRatio(
                    decimal(node.get("warehouse")),
                    decimal(node.get("market")),
                    decimal(node.get("hq")));
        } catch (Exception e) {
            return SplitRatio.FIXED;
        }
    }

    private static BigDecimal decimal(JsonNode node) {
        return node == null || node.isNull() ? BigDecimal.ZERO : node.decimalValue();
    }

    private static Map<String, Integer> emptyByStatus() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (String s : STATUS_ORDER) map.put(s, 0);
        return map;
    }

    private static String statusText(String status) {
        if (status == null) return "";
        return switch (status) {
            case "PENDING_PAY" -> "待支付";
            case "WAIT_ACCEPT" -> "待接单";
            case "PICKING" -> "拣货中";
            case "WAIT_PICKUP" -> "待取货";
            case "DELIVERING" -> "配送中";
            case "COMPLETED" -> "已完成";
            case "CANCELLED" -> "已取消";
            case "REFUNDING" -> "退款中";
            case "REFUNDED" -> "已退款";
            default -> status;
        };
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String money(Object value) {
        if (value == null) return "0.00";
        BigDecimal bd = value instanceof BigDecimal d ? d : new BigDecimal(value.toString());
        return bd.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static LocalDateTime ts(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp ts) return ts.toLocalDateTime();
        if (value instanceof LocalDateTime ldt) return ldt;
        return null;
    }

    private static String format(LocalDateTime value) {
        return value == null ? null : value.format(TS_FMT);
    }
}
