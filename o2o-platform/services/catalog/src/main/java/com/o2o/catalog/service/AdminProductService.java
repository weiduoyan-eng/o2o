package com.o2o.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.AdminAudit;
import com.o2o.common.ErrorCode;
import com.o2o.catalog.dto.AdminProductPageResponse;
import com.o2o.catalog.dto.ProductCreateRequest;
import com.o2o.catalog.dto.ProductDetailResponse;
import com.o2o.catalog.dto.ProductUpdateRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 后台商品库列表（HQ / WAREHOUSE）：按 spuId、shelfCode、status 筛选与分页。
 */
@Service
public class AdminProductService {

    private static final Set<String> ALLOWED_STATUS = Set.of("ON_SALE", "OFF_SALE");
    private static final Pattern SHELF_CODE_PATTERN = Pattern.compile("^[A-Z]-\\d{2}$");
    private static final int DEFAULT_INITIAL_STOCK = 50;

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public AdminProductService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public AdminProductPageResponse list(String spuId, String shelfCode, String status, int page, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE deleted = 0");
        List<Object> args = new ArrayList<>();
        if (spuId != null && !spuId.isBlank()) {
            where.append(" AND spu_id = ?");
            args.add(spuId.trim());
        }
        if (shelfCode != null && !shelfCode.isBlank()) {
            where.append(" AND shelf_code LIKE ?");
            args.add("%" + shelfCode.trim() + "%");
        }
        if (status != null && !status.isBlank()) {
            String normalized = status.trim().toUpperCase();
            if (!ALLOWED_STATUS.contains(normalized)) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid product status: " + status);
            }
            where.append(" AND status = ?");
            args.add(normalized);
        }

        Integer total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_product" + where, Integer.class, args.toArray());

        List<Object> queryArgs = new ArrayList<>(args);
        queryArgs.add(pageSize);
        queryArgs.add((page - 1) * pageSize);
        List<AdminProductPageResponse.ProductItem> items = jdbc.query(
                "SELECT id, spu_id, title, subtitle, price, original_price, cover_url, shelf_code,"
                        + " category_id, is_bundle, bundle_json, support_greeting_card, greeting_card_limit,"
                        + " status, sort_no, (SELECT COALESCE(SUM(i.available),0) FROM t_inventory i"
                        + " JOIN t_sku s ON i.sku_id=s.sku_id WHERE s.spu_id=t_product.spu_id) AS stock_available FROM t_product" + where + " ORDER BY sort_no DESC, id ASC"
                        + " LIMIT ? OFFSET ?",
                (rs, n) -> new AdminProductPageResponse.ProductItem(
                        String.valueOf(rs.getLong("id")),
                        rs.getString("spu_id"),
                        rs.getString("title"),
                        rs.getString("subtitle"),
                        money(rs.getBigDecimal("price")),
                        money(rs.getBigDecimal("original_price")),
                        rs.getString("cover_url"),
                        rs.getString("shelf_code"),
                        rs.getString("category_id"),
                        rs.getInt("is_bundle") == 1,
                        parseBundle(rs.getString("bundle_json")),
                        rs.getInt("support_greeting_card") == 1,
                        rs.getInt("greeting_card_limit"),
                        rs.getString("status"),
                        rs.getInt("sort_no"), ProductService.stockStatus(rs.getInt("stock_available")),
                        List.of()),
                queryArgs.toArray());

        Map<String, List<String>> skusBySpu = loadSkus(items);
        List<AdminProductPageResponse.ProductItem> enriched = new ArrayList<>(items.size());
        for (AdminProductPageResponse.ProductItem item : items) {
            enriched.add(new AdminProductPageResponse.ProductItem(
                    item.id(), item.spuId(), item.title(), item.subtitle(), item.price(),
                    item.originalPrice(), item.coverUrl(), item.shelfCode(), item.categoryId(),
                    item.isBundle(), item.bundleItems(), item.supportGreetingCard(),
                    item.greetingCardLimit(), item.status(), item.sortNo(), item.stockStatus(),
                    skusBySpu.getOrDefault(item.spuId(), List.of())));
        }
        return new AdminProductPageResponse(total == null ? 0 : total, enriched);
    }

    /**
     * POST /api/v1/admin/products · 新增商品（HQ）。
     * 生成 SPU / SKU 编码，写入商品、SKU 与默认库存，供列表、详情与下单链路使用。
     */
    @Transactional
    public AdminProductPageResponse.ProductItem create(ProductCreateRequest req) {
        String title = req.title() == null ? "" : req.title().trim();
        if (title.isEmpty() || title.length() > 200) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "title is required and at most 200 chars");
        }
        BigDecimal price = normalizeMoney(req.price(), "price");
        if (price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "price must be greater than 0");
        }
        BigDecimal originalPrice = req.originalPrice() == null ? null
                : normalizeMoney(req.originalPrice(), "originalPrice");
        if (originalPrice != null && originalPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "originalPrice must be greater than 0");
        }

        String shelfCode = req.shelfCode() == null ? "" : req.shelfCode().trim().toUpperCase();
        if (!SHELF_CODE_PATTERN.matcher(shelfCode).matches()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "shelfCode must match [A-Z]-[0-9][0-9], e.g. A-01");
        }
        Integer shelfDuplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_product WHERE shelf_code = ? AND deleted = 0", Integer.class, shelfCode);
        if (shelfDuplicate != null && shelfDuplicate > 0) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "shelfCode already exists: " + shelfCode);
        }

        String subtitle = cleanText(req.subtitle(), 255, "subtitle");
        String categoryId = cleanText(req.categoryId(), 64, "categoryId");
        String coverUrl = null;
        if (req.images() != null && !req.images().isEmpty()) {
            if (req.images().size() > 10) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "images at most 10 items");
            }
            for (String image : req.images()) {
                if (image != null && !image.isBlank() && coverUrl == null) {
                    coverUrl = cleanText(image, 500, "images");
                }
            }
        }
        if (coverUrl == null) {
            coverUrl = cleanText(req.coverUrl(), 500, "coverUrl");
        }

        List<ProductDetailResponse.BundleItem> bundleItems = parseBundleItems(req.bundleItems());
        boolean isBundle = !bundleItems.isEmpty();
        String bundleJson = isBundle ? writeBundle(bundleItems) : null;
        boolean supportGreetingCard = Boolean.TRUE.equals(req.supportGreetingCard());
        int greetingCardLimit = req.greetingCardLimit() == null ? 20 : req.greetingCardLimit();
        if (greetingCardLimit < 1 || greetingCardLimit > 20) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "greetingCardLimit must be between 1 and 20");
        }
        int sortNo = req.sortNo() == null ? 0 : req.sortNo();

        long newProductId = nextId("t_product", 3000L);
        String spuId = nextSpuId();
        String skuId = "SKU-" + spuId.substring(4) + "-01";
        jdbc.update("INSERT INTO t_product (id, spu_id, title, subtitle, price, original_price, cover_url,"
                        + " shelf_code, category_id, is_bundle, bundle_json, support_greeting_card,"
                        + " greeting_card_limit, status, sort_no, deleted)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ON_SALE', ?, 0)",
                newProductId, spuId, title, subtitle, price, originalPrice, coverUrl,
                shelfCode, categoryId, isBundle ? 1 : 0, bundleJson, supportGreetingCard ? 1 : 0,
                greetingCardLimit, sortNo);

        long newSkuId = nextId("t_sku", 4000L);
        jdbc.update("INSERT INTO t_sku (id, sku_id, spu_id, spec_json, price, status)"
                        + " VALUES (?, ?, ?, '{\"spec\":\"standard\"}', ?, 'ON_SALE')",
                newSkuId, skuId, spuId, price);

        List<Long> warehouseIds = jdbc.queryForList("SELECT DISTINCT warehouse_id FROM t_inventory", Long.class);
        long inventoryId = nextId("t_inventory", 5000L);
        for (Long warehouseId : warehouseIds) {
            jdbc.update("INSERT INTO t_inventory (id, warehouse_id, sku_id, available, locked, version)"
                            + " VALUES (?, ?, ?, ?, 0, 0)",
                    inventoryId++, warehouseId, skuId, DEFAULT_INITIAL_STOCK);
        }

        AdminAudit.record(jdbc,"PRODUCT_CREATE",spuId);
        return new AdminProductPageResponse.ProductItem(
                String.valueOf(newProductId), spuId, title, subtitle, money(price), money(originalPrice),
                coverUrl, shelfCode, categoryId, isBundle, bundleItems, supportGreetingCard,
                greetingCardLimit, "ON_SALE", sortNo, ProductService.stockStatus(warehouseIds.size()*DEFAULT_INITIAL_STOCK), List.of(skuId));
    }

    /**
     * PUT /api/v1/admin/products/{id} · 编辑商品 / 上下架（HQ）。
     * 仅更新非空字段，同步 SKU 价格与上架状态；历史订单快照存于 trade 服务，不受影响。
     */
    @Transactional
    public AdminProductPageResponse.ProductItem update(String id, ProductUpdateRequest req) {
        Long productId = resolveProductId(id);
        List<String> spuRows = jdbc.query(
                "SELECT spu_id FROM t_product WHERE id = ? AND deleted = 0 FOR UPDATE",
                (rs, n) -> rs.getString("spu_id"), productId);
        if (spuRows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "product not found: " + id);
        }
        String spuId = spuRows.get(0);

        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        BigDecimal newPrice = null;
        String newStatus = null;

        if (req.title() != null) {
            String title = cleanText(req.title(), 200, "title");
            if (title == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "title must not be blank");
            }
            sets.add("title = ?");
            args.add(title);
        }
        if (req.subtitle() != null) {
            sets.add("subtitle = ?");
            args.add(cleanText(req.subtitle(), 255, "subtitle"));
        }
        if (req.price() != null) {
            BigDecimal price = normalizeMoney(req.price(), "price");
            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "price must be greater than 0");
            }
            sets.add("price = ?");
            args.add(price);
            newPrice = price;
        }
        if (req.originalPrice() != null) {
            BigDecimal originalPrice = normalizeMoney(req.originalPrice(), "originalPrice");
            if (originalPrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "originalPrice must be greater than 0");
            }
            sets.add("original_price = ?");
            args.add(originalPrice);
        }
        if (req.shelfCode() != null) {
            String shelfCode = req.shelfCode().trim().toUpperCase();
            if (!SHELF_CODE_PATTERN.matcher(shelfCode).matches()) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "shelfCode must match [A-Z]-[0-9][0-9], e.g. A-01");
            }
            Integer duplicate = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM t_product WHERE shelf_code = ? AND deleted = 0 AND id <> ?",
                    Integer.class, shelfCode, productId);
            if (duplicate != null && duplicate > 0) {
                throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "shelfCode already exists: " + shelfCode);
            }
            sets.add("shelf_code = ?");
            args.add(shelfCode);
        }
        if (req.categoryId() != null) {
            sets.add("category_id = ?");
            args.add(cleanText(req.categoryId(), 64, "categoryId"));
        }
        String coverUrl = null;
        boolean coverProvided = false;
        if (req.images() != null) {
            if (req.images().size() > 10) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "images at most 10 items");
            }
            for (String image : req.images()) {
                if (image != null && !image.isBlank()) {
                    coverUrl = cleanText(image, 500, "images");
                    break;
                }
            }
            coverProvided = true;
        }
        if (req.coverUrl() != null) {
            coverUrl = cleanText(req.coverUrl(), 500, "coverUrl");
            coverProvided = true;
        }
        if (coverProvided) {
            sets.add("cover_url = ?");
            args.add(coverUrl);
        }
        if (req.bundleItems() != null) {
            List<ProductDetailResponse.BundleItem> items = parseBundleItems(req.bundleItems());
            sets.add("is_bundle = ?");
            args.add(items.isEmpty() ? 0 : 1);
            sets.add("bundle_json = ?");
            args.add(items.isEmpty() ? null : writeBundle(items));
        }
        if (req.supportGreetingCard() != null) {
            sets.add("support_greeting_card = ?");
            args.add(req.supportGreetingCard() ? 1 : 0);
        }
        if (req.greetingCardLimit() != null) {
            int limit = req.greetingCardLimit();
            if (limit < 1 || limit > 20) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "greetingCardLimit must be between 1 and 20");
            }
            sets.add("greeting_card_limit = ?");
            args.add(limit);
        }
        if (req.sortNo() != null) {
            sets.add("sort_no = ?");
            args.add(req.sortNo());
        }
        if (req.status() != null) {
            String status = req.status().trim().toUpperCase();
            if (!ALLOWED_STATUS.contains(status)) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid product status: " + req.status());
            }
            sets.add("status = ?");
            args.add(status);
            newStatus = status;
        }

        if (req.stock() != null) {
            if (!sets.isEmpty()) throw new BizException(ErrorCode.INVALID_PARAMETER,"Stock adjustment must be sent separately");
            adjustStock(spuId, req.stock());
            return findItem(productId);
        }
        if (sets.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "at least one field must be provided to update");
        }
        args.add(productId);
        int updated = jdbc.update("UPDATE t_product SET " + String.join(", ", sets)
                + " WHERE id = ? AND deleted = 0", args.toArray());
        if (updated == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "product not found: " + id);
        }
        if (newPrice != null) {
            jdbc.update("UPDATE t_sku SET price = ? WHERE spu_id = ?", newPrice, spuId);
        }
        if (newStatus != null) {
            jdbc.update("UPDATE t_sku SET status = ? WHERE spu_id = ?", newStatus, spuId);
        }
        AdminAudit.record(jdbc,"PRODUCT_UPDATE",spuId+" "+String.join(", ",sets));
        return findItem(productId);
    }

    private void adjustStock(String spuId, ProductUpdateRequest.StockAdjustment stock) {
        if (stock.warehouseId()==null || stock.skuId()==null || stock.delta()==null || stock.delta()==0
                || Math.abs((long)stock.delta())>1000000 || stock.expectedVersion()==null || stock.expectedVersion()<0)
            throw new BizException(ErrorCode.INVALID_PARAMETER,"Invalid stock adjustment");
        int changed = jdbc.update("UPDATE t_inventory SET available=available+?, version=version+1 "
                        + "WHERE warehouse_id=? AND sku_id=? AND version=? AND available+? BETWEEN 0 AND 2147483647 "
                        + "AND sku_id IN (SELECT sku_id FROM t_sku WHERE spu_id=?)",
                stock.delta(),stock.warehouseId(),stock.skuId(),stock.expectedVersion(),stock.delta(),spuId);
        if (changed!=1) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Stock unavailable or version changed");
        AdminAudit.record(jdbc,"STOCK_ADJUST",spuId+" "+stock.skuId()+" warehouse="+stock.warehouseId()
                +" delta="+stock.delta()+" version="+stock.expectedVersion());
    }

    private Long resolveProductId(String id) {
        if (id == null || id.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "product id is required");
        }
        String key = id.trim();
        if (key.matches("\\d+")) {
            return Long.parseLong(key);
        }
        if (!key.matches("SPU-\\d+")) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "product id must be numeric or SPU-xxxx: " + id);
        }
        List<Long> ids = jdbc.query("SELECT id FROM t_product WHERE spu_id = ? AND deleted = 0",
                (rs, n) -> rs.getLong("id"), key);
        if (ids.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "product not found: " + id);
        }
        return ids.get(0);
    }

    private AdminProductPageResponse.ProductItem findItem(long productId) {
        List<AdminProductPageResponse.ProductItem> rows = jdbc.query(
                "SELECT id, spu_id, title, subtitle, price, original_price, cover_url, shelf_code,"
                        + " category_id, is_bundle, bundle_json, support_greeting_card, greeting_card_limit,"
                        + " status, sort_no, (SELECT COALESCE(SUM(i.available),0) FROM t_inventory i"
                        + " JOIN t_sku s ON i.sku_id=s.sku_id WHERE s.spu_id=t_product.spu_id) AS stock_available FROM t_product WHERE id = ? AND deleted = 0",
                (rs, n) -> new AdminProductPageResponse.ProductItem(
                        String.valueOf(rs.getLong("id")),
                        rs.getString("spu_id"),
                        rs.getString("title"),
                        rs.getString("subtitle"),
                        money(rs.getBigDecimal("price")),
                        money(rs.getBigDecimal("original_price")),
                        rs.getString("cover_url"),
                        rs.getString("shelf_code"),
                        rs.getString("category_id"),
                        rs.getInt("is_bundle") == 1,
                        parseBundle(rs.getString("bundle_json")),
                        rs.getInt("support_greeting_card") == 1,
                        rs.getInt("greeting_card_limit"),
                        rs.getString("status"),
                        rs.getInt("sort_no"), ProductService.stockStatus(rs.getInt("stock_available")),
                        List.of()),
                productId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "product not found: " + productId);
        }
        AdminProductPageResponse.ProductItem item = rows.get(0);
        List<String> skuIds = jdbc.queryForList(
                "SELECT sku_id FROM t_sku WHERE spu_id = ? ORDER BY id", String.class, item.spuId());
        return new AdminProductPageResponse.ProductItem(
                item.id(), item.spuId(), item.title(), item.subtitle(), item.price(),
                item.originalPrice(), item.coverUrl(), item.shelfCode(), item.categoryId(),
                item.isBundle(), item.bundleItems(), item.supportGreetingCard(),
                item.greetingCardLimit(), item.status(), item.sortNo(), item.stockStatus(), skuIds);
    }

    private static BigDecimal normalizeMoney(BigDecimal value, String field) {
        if (value == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, field + " is required");
        }
        if (value.scale() > 2) {
            return value.setScale(2, RoundingMode.HALF_UP);
        }
        return value;
    }

    private static String cleanText(String raw, int maxLength, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLength) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, field + " is too long (max " + maxLength + ")");
        }
        return trimmed;
    }

    private List<ProductDetailResponse.BundleItem> parseBundleItems(List<ProductCreateRequest.BundleItem> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        if (raw.size() > 20) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "bundleItems at most 20 items");
        }
        List<ProductDetailResponse.BundleItem> result = new ArrayList<>(raw.size());
        for (ProductCreateRequest.BundleItem item : raw) {
            if (item == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "bundleItems contains null item");
            }
            String name = cleanText(item.name(), 100, "bundleItems.name");
            if (name == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "bundleItems.name is required");
            }
            int qty = item.qty() == null ? 0 : item.qty();
            if (qty < 1 || qty > 999) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "bundleItems.qty must be between 1 and 999");
            }
            result.add(new ProductDetailResponse.BundleItem(name, qty,
                    cleanText(item.imageUrl(), 500, "bundleItems.imageUrl")));
        }
        return result;
    }

    private String writeBundle(List<ProductDetailResponse.BundleItem> items) {
        try {
            return objectMapper.writeValueAsString(items);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "failed to serialize bundleItems");
        }
    }

    private long nextId(String table, long fallback) {
        Long max = jdbc.queryForObject("SELECT COALESCE(MAX(id), ?) FROM " + table, Long.class, fallback);
        return (max == null ? fallback : max) + 1;
    }

    private String nextSpuId() {
        int max = 1000;
        for (String spu : jdbc.queryForList("SELECT spu_id FROM t_product WHERE spu_id LIKE 'SPU-%'", String.class)) {
            String digits = spu.substring(4);
            try {
                max = Math.max(max, Integer.parseInt(digits));
            } catch (NumberFormatException ignored) {
                // 忽略非标准 SPU 编码
            }
        }
        return "SPU-" + (max + 1);
    }

    private Map<String, List<String>> loadSkus(List<AdminProductPageResponse.ProductItem> items) {
        Map<String, List<String>> result = new HashMap<>();
        if (items.isEmpty()) {
            return result;
        }
        String placeholders = String.join(",", Collections.nCopies(items.size(), "?"));
        Object[] spus = items.stream().map(AdminProductPageResponse.ProductItem::spuId).toArray();
        jdbc.query("SELECT spu_id, sku_id FROM t_sku WHERE spu_id IN (" + placeholders + ") ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> result
                        .computeIfAbsent(rs.getString("spu_id"), k -> new ArrayList<>())
                        .add(rs.getString("sku_id")), spus);
        return result;
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private List<ProductDetailResponse.BundleItem> parseBundle(String json) {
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
