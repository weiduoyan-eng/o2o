package com.o2o.trade.dto;

/**
 * POST /api/v1/callbacks/delivery · 三方跑腿平台配送状态与轨迹回调请求体。
 */
public class DeliveryCallbackRequest {

    private String deliveryNo;
    private String status;
    private Location location;
    private String occurredAt;

    public String getDeliveryNo() { return deliveryNo; }
    public void setDeliveryNo(String deliveryNo) { this.deliveryNo = deliveryNo; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Location getLocation() { return location; }
    public void setLocation(Location location) { this.location = location; }

    public String getOccurredAt() { return occurredAt; }
    public void setOccurredAt(String occurredAt) { this.occurredAt = occurredAt; }

    public static class Location {
        private Double lng;
        private Double lat;

        public Double getLng() { return lng; }
        public void setLng(Double lng) { this.lng = lng; }

        public Double getLat() { return lat; }
        public void setLat(Double lat) { this.lat = lat; }
    }
}
