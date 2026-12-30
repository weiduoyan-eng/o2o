package com.o2o.geo.dto;

import java.math.BigDecimal;

/**
 * GET /api/v1/geo/reverse 响应体
 */
public record GeoReverseResponse(String district, String address, Location location) {

    public record Location(BigDecimal lng, BigDecimal lat) {}
    public String getFormattedAddress() { return address; }
}
