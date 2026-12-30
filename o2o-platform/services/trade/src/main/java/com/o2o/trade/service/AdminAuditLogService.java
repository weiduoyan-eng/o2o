package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.AuditLogPageResponse;
import com.o2o.trade.dto.AuditLogPageResponse.AuditLogItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 操作审计日志：合并状态机流转日志（t_order_status_log）与后台操作审计（t_op_log），
 * 按时间倒序分页；HQ 查看全量，WAREHOUSE 仅查看 owner_id 与自身 userId 匹配的仓库订单。
 */
@Service
public class AdminAuditLogService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;

    public AdminAuditLogService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public AuditLogPageResponse list(int page, int pageSize, String orderNo) {
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "page >= 1 and pageSize in 1..100 are required");
        }
        final String filterOrderNo = orderNo == null || orderNo.isBlank() ? null : orderNo.trim();

        Set<String> allowed = null;
        UserContext.CurrentUser current = UserContext.get();
        if (current != null && current.role() == Role.WAREHOUSE) {
            List<Long> ownedWarehouseIds = jdbc.query(
                    "SELECT id FROM t_warehouse WHERE owner_id = ? AND deleted = 0",
                    (rs, n) -> rs.getLong("id"), current.userId());
            Set<String> ownedOrders = new HashSet<>();
            if (!ownedWarehouseIds.isEmpty()) {
                String ph = String.join(",", java.util.Collections.nCopies(ownedWarehouseIds.size(), "?"));
                jdbc.query("SELECT order_no FROM t_order WHERE warehouse_id IN (" + ph + ")",
                        ps -> {
                            for (int i = 0; i < ownedWarehouseIds.size(); i++) ps.setLong(i + 1, ownedWarehouseIds.get(i));
                        },
                        (RowCallbackHandler) rs -> ownedOrders.add(rs.getString("order_no")));
            }
            allowed = ownedOrders;
        }
        final Set<String> allowedOrderNos = allowed;

        List<Row> rows = new ArrayList<>();
        jdbc.query("SELECT id, order_no, from_status, to_status, operator, remark, created_at "
                        + "FROM t_order_status_log" + (filterOrderNo == null ? "" : " WHERE order_no = ?") + " ORDER BY id",
                ps -> { if (filterOrderNo != null) ps.setString(1, filterOrderNo); },
                (RowCallbackHandler) rs -> rows.add(new Row("S-" + rs.getLong("id"), rs.getLong("id"), rs.getString("order_no"),
                            rs.getString("from_status"), rs.getString("to_status"), rs.getString("operator"),
                            inferRole(rs.getString("operator")), "STATUS_CHANGE", rs.getString("remark"),
                            null, "STATUS_LOG", rs.getTimestamp("created_at"))));

        jdbc.query("SELECT id, order_no, from_status, to_status, operator, operator_role, action, remark, "
                        + "trace_id, created_at FROM t_op_log"
                        + (filterOrderNo == null ? "" : " WHERE order_no = ?") + " ORDER BY id",
                ps -> { if (filterOrderNo != null) ps.setString(1, filterOrderNo); },
                (RowCallbackHandler) rs -> {
                    String operator = rs.getString("operator");
                    String role = rs.getString("operator_role");
                    rows.add(new Row("O-" + rs.getLong("id"), rs.getLong("id"), rs.getString("order_no"),
                            rs.getString("from_status"), rs.getString("to_status"), operator,
                            role == null || role.isBlank() ? inferRole(operator) : role,
                            rs.getString("action"), rs.getString("remark"),
                            rs.getString("trace_id"), "OP_LOG", rs.getTimestamp("created_at")));
                });

        rows.removeIf(r -> allowedOrderNos != null
                && (r.orderNo() == null || !allowedOrderNos.contains(r.orderNo())));
        rows.sort(Comparator.comparing(Row::createdAt).reversed()
                .thenComparing(Comparator.comparingLong(Row::sortId).reversed())
                .thenComparing(Comparator.comparing(Row::id).reversed()));

        long total = rows.size();
        int from = Math.min((page - 1) * pageSize, rows.size());
        int to = Math.min(from + pageSize, rows.size());
        List<AuditLogItem> list = new ArrayList<>();
        for (Row r : rows.subList(from, to)) {
            list.add(new AuditLogItem(r.id(), r.orderNo(), r.fromStatus(), r.toStatus(),
                    r.operator(), r.operatorRole(), r.action(), r.remark(), r.traceId(),
                    r.source(), format(r.createdAt())));
        }
        return new AuditLogPageResponse(page, pageSize, total, list);
    }

    private static String inferRole(String operator) {
        if (operator == null || operator.isBlank()) return "SYSTEM";
        return switch (operator.trim().toUpperCase()) {
            case "HQ" -> "HQ";
            case "WAREHOUSE" -> "WAREHOUSE";
            case "MARKET" -> "MARKET";
            case "CONSUMER", "USER" -> "CONSUMER";
            case "RIDER" -> "RIDER";
            default -> "SYSTEM";
        };
    }

    private static String format(Timestamp value) {
        return value == null ? null : value.toLocalDateTime().format(TS_FMT);
    }

    private record Row(String id, long sortId, String orderNo, String fromStatus, String toStatus,
                       String operator, String operatorRole, String action,
                       String remark, String traceId, String source, Timestamp createdAt) {}
}
