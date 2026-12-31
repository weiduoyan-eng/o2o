package com.o2o.trade.dto;

import java.util.List;
import java.util.Map;

/**
 * GET /api/v1/orders/{orderNo} 响应 data
 * 兼容接口文档字段与 Mock 的订单快照字段
 */
public class OrderDetailResponse {

    private final String orderNo;
    private final String status;
    private final String statusText;
    private final String amount;
    private final String deliveryFee;
    private final String discount;
    private final String payAmount;
    private final String payExpireAt;
    private final String warehouseId;
    private final String deliveryNo;
    private final Integer etaMinutes;
    private final String snapshotId;
    private final String referrerId;
    public String getReferrerId() { return referrerId; }
    private final SplitRatio splitRatio;
    private final Map<String, Object> address;
    private final String greetingCard;
    private final String cancelReason;
    private final List<DetailItem> items;
    private final String createdAt;

    public OrderDetailResponse(String orderNo, String status, String statusText,
                               String amount, String deliveryFee, String discount, String payAmount,
                               String payExpireAt, String warehouseId, String deliveryNo, Integer etaMinutes,
                               String snapshotId, String referrerId, SplitRatio splitRatio, Map<String, Object> address,
                               String greetingCard, String cancelReason, List<DetailItem> items, String createdAt) {
        this.orderNo = orderNo;
        this.status = status;
        this.statusText = statusText;
        this.amount = amount;
        this.deliveryFee = deliveryFee;
        this.discount = discount;
        this.payAmount = payAmount;
        this.payExpireAt = payExpireAt;
        this.warehouseId = warehouseId;
        this.deliveryNo = deliveryNo;
        this.etaMinutes = etaMinutes;
        this.snapshotId = snapshotId;
        this.referrerId = referrerId;
        this.splitRatio = splitRatio;
        this.address = address;
        this.greetingCard = greetingCard;
        this.cancelReason = cancelReason;
        this.items = items;
        this.createdAt = createdAt;
    }

    public String getOrderNo() { return orderNo; }
    public String getStatus() { return status; }
    public String getStatusText() { return statusText; }
    public String getAmount() { return amount; }
    public String getDeliveryFee() { return deliveryFee; }
    public String getDiscount() { return discount; }
    public String getPayAmount() { return payAmount; }
    public String getPayExpireAt() { return payExpireAt; }
    public String getWarehouseId() { return warehouseId; }
    public String getDeliveryNo() { return deliveryNo; }
    public Integer getEtaMinutes() { return etaMinutes; }
    public String getSnapshotId() { return snapshotId; }
    public SplitRatio getSplitRatio() { return splitRatio; }
    public Map<String, Object> getAddress() { return address; }
    public String getGreetingCard() { return greetingCard; }
    public String getCancelReason() { return cancelReason; }
    public List<DetailItem> getItems() { return items; }
    public String getCreatedAt() { return createdAt; }

    public static class DetailItem {
        private final String skuId;
        private final String spuId;
        private final String title;
        private final int qty;
        private final String price;
        private final String amount;

        public DetailItem(String skuId, String spuId, String title, int qty, String price, String amount) {
            this.skuId = skuId;
            this.spuId = spuId;
            this.title = title;
            this.qty = qty;
            this.price = price;
            this.amount = amount;
        }

        public String getSkuId() { return skuId; }
        public String getSpuId() { return spuId; }
        public String getTitle() { return title; }
        public int getQty() { return qty; }
        public String getPrice() { return price; }
        public String getAmount() { return amount; }
    }
}
