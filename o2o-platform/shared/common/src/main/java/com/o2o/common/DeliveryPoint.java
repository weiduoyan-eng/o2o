package com.o2o.common;

import java.math.BigDecimal;
import java.util.Map;

/** Delivery distances use unrounded coordinates. Only presentation should round them. */
public record DeliveryPoint(double lng, double lat) {
    private static final double EARTH_RADIUS_M = 6371000.0;

    public DeliveryPoint {
        if (!Double.isFinite(lng) || !Double.isFinite(lat) || Math.abs(lng) > 180 || Math.abs(lat) > 90) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid lng/lat");
        }
    }

    public static DeliveryPoint fromAddress(Map<?, ?> address) {
        if (!address.containsKey("location")) return null;
        if (!(address.get("location") instanceof Map<?, ?> point)
                || !(point.get("lng") instanceof Number x) || !(point.get("lat") instanceof Number y)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "location requires lng and lat");
        }
        return new DeliveryPoint(x.doubleValue(), y.doubleValue());
    }

    public double distanceKm(double warehouseLng, double warehouseLat) {
        return haversineMeters(lng, lat, warehouseLng, warehouseLat) / 1000.0;
    }

    public static BigDecimal fee(BigDecimal amount, double distanceKm) {
        if (amount.compareTo(new BigDecimal("29.00")) >= 0) return new BigDecimal("0.00");
        return new BigDecimal(distanceKm <= 3 ? "5.00" : "8.00");
    }

    private static double haversineMeters(double lng1, double lat1, double lng2, double lat2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
