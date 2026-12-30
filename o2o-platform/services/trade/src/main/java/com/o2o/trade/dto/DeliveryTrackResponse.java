package com.o2o.trade.dto;

import java.util.List;

/**
 * GET /api/v1/deliveries/{deliveryNo}/track 响应体：骑手实时轨迹与预计送达倒计时。
 */
public record DeliveryTrackResponse(
        String deliveryNo,
        String status,
        Rider rider,
        Location currentLocation,
        int remainMinutes,
        String etaAt,
        long remainSeconds,
        List<TrackPoint> track
) {
    public record Rider(String name, String phoneMasked) {}

    public record Location(double lng, double lat) {}

    public record TrackPoint(double lng, double lat, String at) {}
}
