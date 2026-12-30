package com.o2o.catalog.service;

import com.o2o.catalog.dto.ProductStockResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 指定仓库实时可售库存：支持商品数字 ID / SPU 编码 / SKU 编码，汇总该商品下所有 SKU 的 available 与 locked。
 */
@Service
public class ProductStockService {

    private final JdbcTemplate jdbc;

    public ProductStockService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ProductStockResponse stock(String id, String warehouseId) {
        if (id == null || id.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "product id is required");
        }
        if (warehouseId == null || warehouseId.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "warehouseId is required");
        }
        long warehouse;
        try {
            warehouse = Long.parseLong(warehouseId.trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "warehouseId must be numeric");
        }

        String key = id.trim();
        List<String> skuIds;
        if (key.matches("\\d+")) {
            skuIds = jdbc.queryForList(
                    "SELECT s.sku_id FROM t_sku s JOIN t_product p ON p.spu_id = s.spu_id"
                            + " WHERE p.id = ? AND p.status = 'ON_SALE' AND p.deleted = 0",
                    String.class, Long.parseLong(key));
        } else if (key.startsWith("SKU-")) {
            skuIds = jdbc.queryForList("SELECT sku_id FROM t_sku WHERE sku_id = ?", String.class, key);
        } else {
            skuIds = jdbc.queryForList(
                    "SELECT s.sku_id FROM t_sku s JOIN t_product p ON p.spu_id = s.spu_id"
                            + " WHERE p.spu_id = ? AND p.status = 'ON_SALE' AND p.deleted = 0",
                    String.class, key);
        }
        if (skuIds.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "product not found: " + id);
        }

        String placeholders = String.join(",", skuIds.stream().map(s -> "?").toList());
        List<Object> args = new java.util.ArrayList<>();
        args.add(warehouse);
        args.addAll(skuIds);
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(available), 0), COALESCE(SUM(locked), 0), CASE WHEN COUNT(*)=1 THEN MAX(version) END "
                        + "FROM t_inventory WHERE warehouse_id = ? AND sku_id IN (" + placeholders + ")",
                (rs, n) -> new ProductStockResponse(String.valueOf(warehouse), String.join(",", skuIds),
                        rs.getInt(1), rs.getInt(2), skuIds.size()==1 ? rs.getObject(3,Integer.class) : null), args.toArray());
    }
}
