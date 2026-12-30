package com.o2o.trade.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * POST /api/v1/orders/precheck 请求体：SKU 列表与收货经纬度（不锁库存）
 */
public class PrecheckRequest {

    private List<CartItem> items;
    private BigDecimal lng;
    private BigDecimal lat;

    public List<CartItem> getItems() { return items; }
    public void setItems(List<CartItem> items) { this.items = items; }
    public BigDecimal getLng() { return lng; }
    public void setLng(BigDecimal lng) { this.lng = lng; }
    public BigDecimal getLat() { return lat; }
    public void setLat(BigDecimal lat) { this.lat = lat; }

    public static class CartItem {
        private String skuId;
        private Integer qty;

        public String getSkuId() { return skuId; }
        public void setSkuId(String skuId) { this.skuId = skuId; }
        public Integer getQty() { return qty; }
        public void setQty(Integer qty) { this.qty = qty; }
    }
}
