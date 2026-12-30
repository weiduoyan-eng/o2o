package com.o2o.catalog.service;

import com.o2o.catalog.dto.ProductListResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 商品瀑布流列表：关键词 / 分类 / 仓库可售库存 / 价格区间过滤 + 分页。
 * 库存按 SPU 汇总其 SKU 在指定仓库（或全部仓库）的 available，低于 20 视为 LOW，0 视为 OUT_OF_STOCK。
 */
@Service
public class ProductService {

    public static final int LOW_STOCK_THRESHOLD = 20;

    private final JdbcTemplate jdbc;

    public ProductService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ProductListResponse list(String keyword, String categoryId, String warehouseId,
                                    BigDecimal minPrice, BigDecimal maxPrice, int page, int pageSize) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "minPrice must not exceed maxPrice");
        }

        Long warehouse = null;
        if (warehouseId != null && !warehouseId.isBlank()) {
            try {
                warehouse = Long.parseLong(warehouseId.trim());
            } catch (NumberFormatException e) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "warehouseId must be numeric");
            }
        }

        List<Object> args = new ArrayList<>();
        String stockJoin = buildStockJoin(warehouse, args);
        String where = buildWhere(keyword, categoryId, warehouse != null, minPrice, maxPrice, args);

        String fromClause = " FROM t_product p LEFT JOIN (" + stockJoin + ") stock ON stock.spu_id = p.spu_id"
                + where;

        Integer total = jdbc.queryForObject("SELECT COUNT(*)" + fromClause, Integer.class, args.toArray());

        List<Object> queryArgs = new ArrayList<>(args);
        queryArgs.add(pageSize);
        queryArgs.add((long)(page - 1) * pageSize);
        List<ProductListResponse.ProductItem> list = jdbc.query(
                "SELECT p.spu_id, p.title, p.price, p.original_price, p.cover_url, p.shelf_code,"
                        + " p.is_bundle, COALESCE(stock.available, 0) AS stock_available"
                        + fromClause + " ORDER BY p.sort_no ASC, p.id ASC LIMIT ? OFFSET ?",
                (rs, n) -> new ProductListResponse.ProductItem(
                        rs.getString("spu_id"),
                        rs.getString("title"),
                        money(rs.getBigDecimal("price")),
                        money(rs.getBigDecimal("original_price")),
                        rs.getString("cover_url"),
                        rs.getString("shelf_code"),
                        rs.getInt("is_bundle") == 1,
                        stockStatus(rs.getInt("stock_available"))),
                queryArgs.toArray());

        return new ProductListResponse(total == null ? 0 : total, list);
    }

    private String buildStockJoin(Long warehouse, List<Object> args) {
        String filter = " WHERE s.status = 'ON_SALE'" + (warehouse == null ? "" : " AND i.warehouse_id = ?");
        if (warehouse != null) args.add(warehouse);
        return "SELECT s.spu_id, SUM(i.available) AS available FROM t_sku s"
                + " JOIN t_inventory i ON i.sku_id = s.sku_id" + filter
                + " GROUP BY s.spu_id";
    }

    private String buildWhere(String keyword, String categoryId, boolean warehouseFilter,
                              BigDecimal minPrice, BigDecimal maxPrice, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE p.status = 'ON_SALE' AND p.deleted = 0");
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim().replace("!","!!").replace("%","!%").replace("_","!_") + "%";
            where.append(" AND (LOWER(p.title) LIKE LOWER(?) ESCAPE '!' OR LOWER(p.spu_id) LIKE LOWER(?) ESCAPE '!' OR LOWER(p.shelf_code) LIKE LOWER(?) ESCAPE '!')");
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }
        if (categoryId != null && !categoryId.isBlank()) {
            where.append(" AND p.category_id = ?");
            args.add(categoryId.trim());
        }
        if (minPrice != null) {
            where.append(" AND p.price >= ?");
            args.add(minPrice);
        }
        if (maxPrice != null) {
            where.append(" AND p.price <= ?");
            args.add(maxPrice);
        }
        if (warehouseFilter) {
            where.append(" AND COALESCE(stock.available, 0) > 0");
        }
        return where.toString();
    }

    public static String stockStatus(int available) {
        if (available <= 0) return "OUT_OF_STOCK";
        if (available < LOW_STOCK_THRESHOLD) return "LOW";
        return "AVAILABLE";
    }

    public static String money(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
