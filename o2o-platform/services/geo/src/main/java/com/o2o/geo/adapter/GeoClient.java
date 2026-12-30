package com.o2o.geo.adapter;

import java.math.BigDecimal;

/**
 * 逆地址解析适配器：开发态走 MockGeoClient，生产可替换为腾讯位置服务 / 高德实现。
 */
public interface GeoClient {

    Result reverse(BigDecimal lng, BigDecimal lat);

    record Result(String district, String address) {}
}
