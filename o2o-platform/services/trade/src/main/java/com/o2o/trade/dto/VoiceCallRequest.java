package com.o2o.trade.dto;

/**
 * POST /api/v1/voice-calls · 发起语音外呼（仓库接单超时提醒）
 */
public class VoiceCallRequest {
    private String phone;
    private String warehouseId;
    private String orderNo;
    private String template;

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getTemplate() { return template; }
    public void setTemplate(String template) { this.template = template; }
}
