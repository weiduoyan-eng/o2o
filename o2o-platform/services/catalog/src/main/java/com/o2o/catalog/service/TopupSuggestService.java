package com.o2o.catalog.service;

import com.o2o.catalog.dto.ProductListResponse;
import com.o2o.catalog.dto.TopupSuggestRequest;
import com.o2o.catalog.dto.TopupSuggestResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 满 29 元免配送费智能凑单：计算当前金额与差额，按仓库可售库存推荐最接近差额的商品。
 */
@Service
public class TopupSuggestService {

    private static final BigDecimal THRESHOLD = new BigDecimal("29.00");
    private static final int MAX_SUGGESTIONS = 3;

    private final JdbcTemplate jdbc;

    public TopupSuggestService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public TopupSuggestResponse suggest(TopupSuggestRequest req) {
        long warehouse;
        try {
            warehouse = Long.parseLong(req.warehouseId().trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "warehouseId must be numeric");
        }

        List<String> skuIds = req.items().stream().map(TopupSuggestRequest.CartItem::skuId).toList();
        Map<String, BigDecimal> prices = loadSkuPrices(skuIds);
        BigDecimal current = BigDecimal.ZERO;
        Set<String> cartSpus = new HashSet<>();
        for (TopupSuggestRequest.CartItem item : req.items()) {
            String sku = item.skuId().trim();
            BigDecimal price = prices.get(sku);
            if (price == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "SKU not found: " + sku);
            }
            current = current.add(price.multiply(BigDecimal.valueOf(item.qty())));
            cartSpus.addAll(jdbc.queryForList("SELECT spu_id FROM t_sku WHERE sku_id = ?", String.class, sku));
        }
        current = current.setScale(2, RoundingMode.HALF_UP);
        BigDecimal gap = THRESHOLD.subtract(current).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        boolean freeDelivery = current.compareTo(THRESHOLD) >= 0;

        List<ProductListResponse.ProductItem> suggestions = freeDelivery
                ? List.of()
                : loadSuggestions(warehouse, cartSpus, gap);

        return new TopupSuggestResponse(money(current), money(THRESHOLD), money(gap), freeDelivery, suggestions);
    }

    private Map<String, BigDecimal> loadSkuPrices(List<String> skuIds) {
        String placeholders = String.join(",", skuIds.stream().map(s -> "?").toList());
        Map<String, BigDecimal> prices = new HashMap<>();
        jdbc.query("SELECT s.sku_id, s.price FROM t_sku s JOIN t_product p ON p.spu_id=s.spu_id WHERE s.sku_id IN (" + placeholders + ") AND s.status='ON_SALE' AND p.status='ON_SALE' AND p.deleted=0",
                rs -> { prices.put(rs.getString("sku_id"), rs.getBigDecimal("price")); },
                skuIds.toArray());
        return prices;
    }

    private List<ProductListResponse.ProductItem> loadSuggestions(long warehouse, Set<String> cartSpus, BigDecimal gap) {
        List<ProductListResponse.ProductItem> candidates = jdbc.query(
                "SELECT p.spu_id, p.title, p.price, p.original_price, p.cover_url, p.shelf_code, p.is_bundle,"
                        + " COALESCE(stock.available, 0) AS stock_available"
                        + " FROM t_product p"
                        + " LEFT JOIN (SELECT s.spu_id, SUM(i.available) AS available FROM t_sku s"
                        + " JOIN t_inventory i ON i.sku_id = s.sku_id WHERE i.warehouse_id = ? AND s.status='ON_SALE' GROUP BY s.spu_id) stock"
                        + " ON stock.spu_id = p.spu_id"
                        + " WHERE p.status = 'ON_SALE' AND p.deleted = 0 AND COALESCE(stock.available, 0) > 0"
                        + " ORDER BY p.sort_no ASC, p.id ASC",
                (rs, n) -> new ProductListResponse.ProductItem(
                        rs.getString("spu_id"),
                        rs.getString("title"),
                        ProductService.money(rs.getBigDecimal("price")),
                        ProductService.money(rs.getBigDecimal("original_price")),
                        rs.getString("cover_url"),
                        rs.getString("shelf_code"),
                        rs.getInt("is_bundle") == 1,
                        ProductService.stockStatus(rs.getInt("stock_available"))),
                warehouse);

        return candidates.stream()
                .filter(p -> !cartSpus.contains(p.spuId()))
                .sorted(Comparator
                        .comparing((ProductListResponse.ProductItem p) ->
                                new BigDecimal(p.price()).subtract(gap).abs())
                        .thenComparing(p -> new BigDecimal(p.price()))
                        .thenComparing(ProductListResponse.ProductItem::spuId))
                .limit(MAX_SUGGESTIONS)
                .toList();
    }

    private String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
