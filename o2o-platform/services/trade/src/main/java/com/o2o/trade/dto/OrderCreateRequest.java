package com.o2o.trade.dto;

import java.util.List;
import java.util.Map;

/**
 * POST /api/v1/orders 请求体
 */
public class OrderCreateRequest {

    private List<CartItem> items;
    private String warehouseId;
    private String addressId;
    private Map<String, Object> address;
    private String greetingCard;
    private String greetingCardId;
    public String getGreetingCardId() { return greetingCardId; }
    public void setGreetingCardId(String value) { greetingCardId = value; }

    public List<CartItem> getItems() { return items; }
    public void setItems(List<CartItem> items) { this.items = items; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getAddressId() { return addressId; }
    public void setAddressId(String addressId) { this.addressId = addressId; }
    public Map<String, Object> getAddress() { return address; }
    public void setAddress(Map<String, Object> address) { this.address = address; }
    public String getGreetingCard() { return greetingCard; }
    public void setGreetingCard(String greetingCard) { this.greetingCard = greetingCard; }

    public static class CartItem {
        private String skuId;
        private Integer qty;

        public String getSkuId() { return skuId; }
        public void setSkuId(String skuId) { this.skuId = skuId; }
        public Integer getQty() { return qty; }
        public void setQty(Integer qty) { this.qty = qty; }
    }
}
