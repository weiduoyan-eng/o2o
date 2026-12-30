package com.o2o.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.catalog.dto.ProductDetailResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 商品详情：支持数字商品 ID 或 SPU 编码查询，含套装内容物拆解与贺卡字数上限。
 */
@Service
public class ProductDetailService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public ProductDetailService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public ProductDetailResponse detail(String id) {
        if (id == null || id.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "product id is required");
        }
        String key = id.trim();
        boolean numeric = key.matches("\\d+");

        String sql = "SELECT p.spu_id, p.title, p.price, p.original_price, p.cover_url, p.shelf_code,"
                + " p.is_bundle, p.bundle_json, p.support_greeting_card, p.greeting_card_limit,"
                + " COALESCE(stock.available, 0) AS stock_available"
                + " FROM t_product p"
                + " LEFT JOIN (SELECT s.spu_id, SUM(i.available) AS available FROM t_sku s"
                + " JOIN t_inventory i ON i.sku_id = s.sku_id GROUP BY s.spu_id) stock"
                + " ON stock.spu_id = p.spu_id"
                + " WHERE p.status = 'ON_SALE' AND p.deleted = 0 AND " + (numeric ? "p.id = ?" : "p.spu_id = ?");

        List<ProductDetailResponse> rows = jdbc.query(sql,
                (rs, n) -> new ProductDetailResponse(
                        rs.getString("spu_id"),
                        rs.getString("title"),
                        ProductService.money(rs.getBigDecimal("price")),
                        ProductService.money(rs.getBigDecimal("original_price")),
                        rs.getString("cover_url"),
                        rs.getString("shelf_code"),
                        rs.getInt("is_bundle") == 1,
                        ProductService.stockStatus(rs.getInt("stock_available")),
                        parseBundleItems(rs.getString("bundle_json")),
                        rs.getInt("support_greeting_card") == 1,
                        rs.getInt("greeting_card_limit")),
                numeric ? Long.parseLong(key) : key);

        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "product not found: " + id);
        }
        return rows.get(0);
    }

    private List<ProductDetailResponse.BundleItem> parseBundleItems(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
