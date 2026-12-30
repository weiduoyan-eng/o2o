package com.o2o.trade.dto;

/**
 * POST /api/v1/deliveries 请求体
 */
public class DeliveryCreateRequest {

    private String orderNo;
    private AddressDto pickupAddress;
    private AddressDto deliveryAddress;
    private String provider;

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public AddressDto getPickupAddress() { return pickupAddress; }
    public void setPickupAddress(AddressDto pickupAddress) { this.pickupAddress = pickupAddress; }
    public AddressDto getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(AddressDto deliveryAddress) { this.deliveryAddress = deliveryAddress; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
}
