package com.o2o.trade.dto;

/**
 * POST /api/v1/orders/precheck 响应：预校验通过结果与价格 / 配送费 / 归属仓库
 */
public class PrecheckResponse {

    private final boolean pass;
    private final String warehouseId;
    private final String warehouseName;
    private final String etaText;
    private final String deliveryFee;
    private final String amount;
    private final String discount;
    private final String payAmount;

    public PrecheckResponse(boolean pass, String warehouseId, String warehouseName,
                            String etaText, String deliveryFee, String amount,
                            String discount, String payAmount) {
        this.pass = pass;
        this.warehouseId = warehouseId;
        this.warehouseName = warehouseName;
        this.etaText = etaText;
        this.deliveryFee = deliveryFee;
        this.amount = amount;
        this.discount = discount;
        this.payAmount = payAmount;
    }

    public boolean isPass() { return pass; }
    public String getWarehouseId() { return warehouseId; }
    public String getWarehouseName() { return warehouseName; }
    public String getEtaText() { return etaText; }
    public String getDeliveryFee() { return deliveryFee; }
    public String getAmount() { return amount; }
    public String getDiscount() { return discount; }
    public String getPayAmount() { return payAmount; }
}
