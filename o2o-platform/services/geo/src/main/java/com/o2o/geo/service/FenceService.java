package com.o2o.geo.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.geo.dto.FencePageResponse;
import com.o2o.geo.dto.FenceWriteRequest;
import com.o2o.geo.dto.FenceWriteResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 电子围栏管理（后台 HQ）：分页查询、新建、编辑（version 递增）、逻辑删除。
 */
@Service
public class FenceService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public FenceService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public FencePageResponse list(String warehouseId, String district, int page, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE deleted = 0");
        List<Object> args = new ArrayList<>();
        if (warehouseId != null && !warehouseId.isBlank()) {
            where.append(" AND warehouse_id = ?");
            args.add(warehouseId.trim());
        }
        if (district != null && !district.isBlank()) {
            where.append(" AND district LIKE ?");
            args.add("%" + district.trim() + "%");
        }

        Integer total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_fence" + where, Integer.class, args.toArray());

        List<Object> queryArgs = new ArrayList<>(args);
        queryArgs.add(pageSize);
        queryArgs.add((page - 1) * pageSize);
        List<FencePageResponse.FenceItem> list = jdbc.query(
                "SELECT id, warehouse_id, district, polygon_json, enabled, version FROM t_fence"
                        + where + " ORDER BY id LIMIT ? OFFSET ?",
                (rs, n) -> new FencePageResponse.FenceItem(
                        String.valueOf(rs.getLong("id")),
                        String.valueOf(rs.getLong("warehouse_id")),
                        rs.getString("district"),
                        parsePolygon(rs.getString("polygon_json")),
                        rs.getInt("enabled") == 1,
                        rs.getInt("version")),
                queryArgs.toArray());

        return new FencePageResponse(total == null ? 0 : total, list);
    }

    @Transactional
    public FenceWriteResponse create(FenceWriteRequest req) {
        long warehouseId = resolveWarehouseId(req.warehouseId());
        String polygonJson = validatePolygon(req.polygon());
        boolean enabled = req.enabled() == null || req.enabled();

        Long maxId = jdbc.queryForObject("SELECT COALESCE(MAX(id), 2000) FROM t_fence", Long.class);
        long newId = (maxId == null ? 2000 : maxId) + 1;

        jdbc.update("INSERT INTO t_fence (id, warehouse_id, district, polygon_json, enabled, version, deleted)"
                        + " VALUES (?, ?, ?, ?, ?, 1, 0)",
                newId, warehouseId, req.district().trim(), polygonJson, enabled ? 1 : 0);

        return new FenceWriteResponse(String.valueOf(newId), String.valueOf(warehouseId),
                req.district().trim(), req.polygon(), enabled, 1);
    }

    @Transactional
    public FenceWriteResponse update(String id, FenceWriteRequest req) {
        long fenceId = parseId(id);
        FenceRow current = findActive(fenceId);
        if (current == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "fence not found: " + id);
        }
        if (req.version() != null && req.version() != current.version()) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "fence version conflict: expected " + current.version() + ", got " + req.version());
        }

        long warehouseId = resolveWarehouseId(req.warehouseId());
        String polygonJson = validatePolygon(req.polygon());
        boolean enabled = req.enabled() == null ? current.enabled() : req.enabled();
        int newVersion = current.version() + 1;
        String district = req.district().trim();

        int updated = jdbc.update(
                "UPDATE t_fence SET warehouse_id = ?, district = ?, polygon_json = ?, enabled = ?, version = ?"
                        + " WHERE id = ? AND deleted = 0 AND version = ?",
                warehouseId, district, polygonJson, enabled ? 1 : 0, newVersion, fenceId, current.version());
        if (updated == 0) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "fence was modified concurrently");
        }

        return new FenceWriteResponse(String.valueOf(fenceId), String.valueOf(warehouseId),
                district, req.polygon(), enabled, newVersion);
    }

    @Transactional
    public void delete(String id) {
        long fenceId = parseId(id);
        FenceRow current = findActive(fenceId);
        if (current == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "fence not found: " + id);
        }

        Integer activeOrders = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_order WHERE warehouse_id = ?"
                        + " AND status NOT IN ('COMPLETED', 'CANCELLED', 'REFUNDED')",
                Integer.class, current.warehouseId());
        if (activeOrders != null && activeOrders > 0) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "fence still covers " + activeOrders + " active order(s)");
        }

        jdbc.update("UPDATE t_fence SET deleted = 1, version = version + 1 WHERE id = ? AND deleted = 0", fenceId);
    }

    private FenceRow findActive(long fenceId) {
        List<FenceRow> rows = jdbc.query(
                "SELECT warehouse_id, enabled, version FROM t_fence WHERE id = ? AND deleted = 0",
                (rs, n) -> new FenceRow(rs.getLong("warehouse_id"), rs.getInt("enabled") == 1, rs.getInt("version")),
                fenceId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private long parseId(String id) {
        try {
            return Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid fence id: " + id);
        }
    }

    private long resolveWarehouseId(String warehouseId) {
        long id;
        try {
            id = Long.parseLong(warehouseId.trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "warehouseId must be numeric");
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_warehouse WHERE id = ? AND deleted = 0", Integer.class, id);
        if (count == null || count == 0) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "warehouse not found: " + warehouseId);
        }
        return id;
    }

    private String validatePolygon(List<List<Double>> polygon) {
        if (polygon == null || polygon.size() < 3) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "polygon requires at least 3 points");
        }
        Set<String> distinctPoints = new HashSet<>();
        for (List<Double> point : polygon) {
            if (point == null || point.size() != 2 || point.get(0) == null || point.get(1) == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "polygon point must be [lng, lat]");
            }
            double lng = point.get(0);
            double lat = point.get(1);
            if (lng < -180 || lng > 180 || lat < -90 || lat > 90) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "polygon coordinate out of range");
            }
            distinctPoints.add(lng + "," + lat);
        }
        if (distinctPoints.size() < 3) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "polygon requires at least 3 distinct points");
        }

        double area2 = 0;
        for (int i = 0; i < polygon.size(); i++) {
            List<Double> a = polygon.get(i);
            List<Double> b = polygon.get((i + 1) % polygon.size());
            area2 += a.get(0) * b.get(1) - b.get(0) * a.get(1);
        }
        if (Math.abs(area2) < 1e-10) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "polygon is degenerate");
        }

        try {
            return objectMapper.writeValueAsString(polygon);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "failed to serialize polygon");
        }
    }

    private List<List<Double>> parsePolygon(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private record FenceRow(long warehouseId, boolean enabled, int version) {}
}
