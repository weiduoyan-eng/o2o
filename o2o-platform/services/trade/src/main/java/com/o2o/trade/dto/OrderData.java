package com.o2o.trade.dto;

/**
 * POST /api/v1/orders 响应 data
 */
public class OrderData {

    private final String orderNo;
    private final String status;
    private final String amount;
    private final String deliveryFee;
    private final String discount;
    private final String payAmount;
    private final String payExpireAt;
    private final String snapshotId;
    private final SplitRatio splitRatio;

    public OrderData(String orderNo, String status, String amount, String deliveryFee,
                     String discount, String payAmount, String payExpireAt,
                     String snapshotId, SplitRatio splitRatio) {
        this.orderNo = orderNo;
        this.status = status;
        this.amount = amount;
        this.deliveryFee = deliveryFee;
        this.discount = discount;
        this.payAmount = payAmount;
        this.payExpireAt = payExpireAt;
        this.snapshotId = snapshotId;
        this.splitRatio = splitRatio;
    }

    public String getOrderNo() { return orderNo; }
    public String getStatus() { return status; }
    public String getAmount() { return amount; }
    public String getDeliveryFee() { return deliveryFee; }
    public String getDiscount() { return discount; }
    public String getPayAmount() { return payAmount; }
    public String getPayExpireAt() { return payExpireAt; }
    public String getSnapshotId() { return snapshotId; }
    public SplitRatio getSplitRatio() { return splitRatio; }
}
