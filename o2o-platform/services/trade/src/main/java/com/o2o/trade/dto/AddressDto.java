package com.o2o.trade.dto;

/**
 * 配送单收/发货地址与坐标
 */
public class AddressDto {

    private String receiver;
    private String phone;
    private String detail;
    private Double lng;
    private Double lat;

    public String getReceiver() { return receiver; }
    public void setReceiver(String receiver) { this.receiver = receiver; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public Double getLng() { return lng; }
    public void setLng(Double lng) { this.lng = lng; }
    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }
}
