package com.o2o.geo.service;

import com.o2o.common.BizException;
import com.o2o.common.AdminAudit;
import com.o2o.common.ErrorCode;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.geo.dto.WarehouseAdminPageResponse;
import com.o2o.geo.dto.WarehouseAuditRequest;
import com.o2o.geo.dto.WarehouseCreateRequest;
import com.o2o.geo.dto.WarehouseStatusRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 后台仓库列表（HQ）：状态 / 行政区筛选、分页，仓库档案主数据在 geo 服务。
 */
@Service
public class AdminWarehouseService {

    private static final Set<String> ALLOWED_STATUS = Set.of("ONLINE", "OFFLINE", "BUSY", "AUDITING");

    private final JdbcTemplate jdbc;

    public AdminWarehouseService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public WarehouseAdminPageResponse list(String status, String district, int page, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE w.deleted = 0");
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            String normalized = status.trim().toUpperCase();
            if (!ALLOWED_STATUS.contains(normalized)) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid warehouse status: " + status);
            }
            where.append(" AND w.status = ?");
            args.add(normalized);
        }
        if (district != null && !district.isBlank()) {
            where.append(" AND EXISTS (SELECT 1 FROM t_fence f WHERE f.warehouse_id = w.id"
                    + " AND f.deleted = 0 AND f.enabled = 1 AND f.district LIKE ?)");
            args.add("%" + district.trim() + "%");
        }

        Integer total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_warehouse w" + where, Integer.class, args.toArray());

        List<Object> queryArgs = new ArrayList<>(args);
        queryArgs.add(pageSize);
        queryArgs.add((page - 1) * pageSize);
        List<WarehouseAdminPageResponse.WarehouseItem> list = jdbc.query(
                "SELECT w.id, w.name, w.owner_id, w.status, w.audit_result, w.lng, w.lat,"
                        + " w.radius, w.business_hours, w.phone, w.address FROM t_warehouse w"
                        + where + " ORDER BY w.id LIMIT ? OFFSET ?",
                (rs, n) -> new WarehouseAdminPageResponse.WarehouseItem(
                        String.valueOf(rs.getLong("id")),
                        rs.getString("name"),
                        rs.getString("owner_id"),
                        rs.getString("status"),
                        rs.getString("audit_result"),
                        rs.getDouble("lng"),
                        rs.getDouble("lat"),
                        rs.getInt("radius"),
                        rs.getString("business_hours"),
                        rs.getString("phone"),
                        rs.getString("address"),
                        null,
                        List.of()),
                queryArgs.toArray());

        Map<String, List<String>> districtsByWarehouse = loadDistricts(list);
        List<WarehouseAdminPageResponse.WarehouseItem> enriched = new ArrayList<>(list.size());
        for (WarehouseAdminPageResponse.WarehouseItem item : list) {
            List<String> districts = districtsByWarehouse.getOrDefault(item.id(), List.of());
            enriched.add(new WarehouseAdminPageResponse.WarehouseItem(
                    item.id(), item.name(), item.ownerId(), item.status(), item.auditResult(),
                    item.lng(), item.lat(), item.radius(), item.businessHours(), item.phone(),
                    item.address(), districts.isEmpty() ? null : districts.get(0), districts));
        }
        return new WarehouseAdminPageResponse(total == null ? 0 : total, enriched);
    }

    @Transactional
    public WarehouseAdminPageResponse.WarehouseItem create(WarehouseCreateRequest req) {
        String hours = normalizeBusinessHours(req.businessHours());
        int radius = req.radius() == null ? 3000 : req.radius();
        String name = req.name().trim();
        String ownerId = req.ownerId().trim();
        String phone = req.phone() == null || req.phone().isBlank() ? null : req.phone().trim();
        String address = req.address() == null || req.address().isBlank() ? null : req.address().trim();

        Integer duplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_warehouse WHERE name = ? AND deleted = 0", Integer.class, name);
        if (duplicate != null && duplicate > 0) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "warehouse name already exists: " + name);
        }

        Long maxId = jdbc.queryForObject("SELECT COALESCE(MAX(id), 1000) FROM t_warehouse", Long.class);
        long newId = (maxId == null ? 1000 : maxId) + 1;
        jdbc.update("INSERT INTO t_warehouse (id, name, owner_id, status, audit_result, lng, lat,"
                        + " radius, business_hours, phone, address, deleted)"
                        + " VALUES (?, ?, ?, 'AUDITING', NULL, ?, ?, ?, ?, ?, ?, 0)",
                newId, name, ownerId, req.lng(), req.lat(), radius, hours, phone, address);

        return new WarehouseAdminPageResponse.WarehouseItem(
                String.valueOf(newId), name, ownerId, "AUDITING", null,
                req.lng().doubleValue(), req.lat().doubleValue(), radius, hours,
                phone, address, null, List.of());
    }

    @Transactional
    public WarehouseAdminPageResponse.WarehouseItem audit(String id, WarehouseAuditRequest req) {
        long warehouseId = parseId(id);
        String result = req.auditResult() == null ? "" : req.auditResult().trim().toUpperCase();
        if (!result.equals("PASS") && !result.equals("REJECT")) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "auditResult must be PASS or REJECT");
        }
        String remark = req.remark() == null || req.remark().isBlank() ? null : req.remark().trim();

        List<WarehouseAuditRow> rows = jdbc.query(
                "SELECT status, audit_result, owner_id FROM t_warehouse WHERE id = ? AND deleted = 0 FOR UPDATE",
                (rs, n) -> new WarehouseAuditRow(rs.getString("status"), rs.getString("audit_result"),
                        rs.getString("owner_id")),
                warehouseId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "warehouse not found: " + id);
        }
        WarehouseAuditRow current = rows.get(0);
        if (!"AUDITING".equals(current.status())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "warehouse audit requires AUDITING status, current: " + current.status());
        }
        if ("PASS".equals(current.auditResult())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "warehouse already audited PASS");
        }

        String nextStatus = "PASS".equals(result) ? "OFFLINE" : "AUDITING";
        jdbc.update("UPDATE t_warehouse SET status = ?, audit_result = ?, audit_remark = ?"
                        + " WHERE id = ? AND deleted = 0 AND status = 'AUDITING'",
                nextStatus, result, remark, warehouseId);
        AdminAudit.record(jdbc,"WAREHOUSE_AUDIT",id+" "+current.auditResult()+" -> "+result);
        return findItem(warehouseId);
    }

    @Transactional
    public WarehouseAdminPageResponse.WarehouseItem updateStatus(String id, WarehouseStatusRequest req) {
        long warehouseId = parseId(id);
        String nextStatus = req.status() == null ? "" : req.status().trim().toUpperCase();
        if (!nextStatus.equals("ONLINE") && !nextStatus.equals("OFFLINE") && !nextStatus.equals("BUSY")) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "status must be ONLINE, OFFLINE or BUSY");
        }

        List<WarehouseAuditRow> rows = jdbc.query(
                "SELECT status, audit_result, owner_id FROM t_warehouse WHERE id = ? AND deleted = 0 FOR UPDATE",
                (rs, n) -> new WarehouseAuditRow(rs.getString("status"), rs.getString("audit_result"),
                        rs.getString("owner_id")),
                warehouseId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "warehouse not found: " + id);
        }
        WarehouseAuditRow current = rows.get(0);
        if (!"PASS".equals(current.auditResult()) || "AUDITING".equals(current.status())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "warehouse must pass audit before status change, current: " + current.status());
        }
        if (UserContext.hasRole(Role.WAREHOUSE)
                && !current.ownerId().equals(UserContext.userId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "warehouse belongs to another owner");
        }

        if (!current.status().equals(nextStatus)) {
            jdbc.update("UPDATE t_warehouse SET status = ? WHERE id = ? AND deleted = 0",
                    nextStatus, warehouseId);
        }
        if (!current.status().equals(nextStatus)) AdminAudit.record(jdbc,"WAREHOUSE_STATUS",id+" "+current.status()+" -> "+nextStatus);
        return findItem(warehouseId);
    }

    private WarehouseAdminPageResponse.WarehouseItem findItem(long warehouseId) {
        List<WarehouseAdminPageResponse.WarehouseItem> rows = jdbc.query(
                "SELECT w.id, w.name, w.owner_id, w.status, w.audit_result, w.lng, w.lat,"
                        + " w.radius, w.business_hours, w.phone, w.address FROM t_warehouse w"
                        + " WHERE w.id = ? AND w.deleted = 0",
                (rs, n) -> new WarehouseAdminPageResponse.WarehouseItem(
                        String.valueOf(rs.getLong("id")),
                        rs.getString("name"),
                        rs.getString("owner_id"),
                        rs.getString("status"),
                        rs.getString("audit_result"),
                        rs.getDouble("lng"),
                        rs.getDouble("lat"),
                        rs.getInt("radius"),
                        rs.getString("business_hours"),
                        rs.getString("phone"),
                        rs.getString("address"),
                        null,
                        List.of()),
                warehouseId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "warehouse not found: " + warehouseId);
        }
        List<String> districts = loadDistricts(rows).getOrDefault(rows.get(0).id(), List.of());
        WarehouseAdminPageResponse.WarehouseItem item = rows.get(0);
        return new WarehouseAdminPageResponse.WarehouseItem(
                item.id(), item.name(), item.ownerId(), item.status(), item.auditResult(),
                item.lng(), item.lat(), item.radius(), item.businessHours(), item.phone(),
                item.address(), districts.isEmpty() ? null : districts.get(0), districts);
    }

    private static long parseId(String id) {
        try {
            return Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid warehouse id: " + id);
        }
    }

    private record WarehouseAuditRow(String status, String auditResult, String ownerId) {}

    private static String normalizeBusinessHours(String raw) {
        String hours = raw == null || raw.isBlank() ? "09:00-22:00" : raw.trim();
        String[] parts = hours.split("-", -1);
        if (parts.length != 2 || !validTime(parts[0]) || !validTime(parts[1])
                || parts[0].compareTo(parts[1]) >= 0) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "businessHours must be HH:mm-HH:mm with start < end");
        }
        return hours;
    }

    private static boolean validTime(String time) {
        if (time.length() != 5 || time.charAt(2) != ':') {
            return false;
        }
        try {
            int h = Integer.parseInt(time.substring(0, 2));
            int m = Integer.parseInt(time.substring(3, 5));
            return h >= 0 && h <= 23 && m >= 0 && m <= 59;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private Map<String, List<String>> loadDistricts(List<WarehouseAdminPageResponse.WarehouseItem> list) {
        Map<String, List<String>> result = new HashMap<>();
        if (list.isEmpty()) {
            return result;
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(list.size(), "?"));
        Object[] ids = list.stream().map(WarehouseAdminPageResponse.WarehouseItem::id).toArray();
        jdbc.query("SELECT warehouse_id, district FROM t_fence WHERE deleted = 0 AND enabled = 1"
                        + " AND warehouse_id IN (" + placeholders + ") ORDER BY id",
                rs -> {
                    String key = String.valueOf(rs.getLong("warehouse_id"));
                    result.computeIfAbsent(key, k -> new ArrayList<>()).add(rs.getString("district"));
                }, ids);
        return result;
    }
}
