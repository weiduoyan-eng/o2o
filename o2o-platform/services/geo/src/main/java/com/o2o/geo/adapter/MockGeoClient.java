package com.o2o.geo.adapter;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * 开发态逆地址解析：按与 t_warehouse / t_fence 初始化数据对齐的深圳地标就近匹配，
 * 并按坐标确定性生成门牌号。生产环境由真实地理编码服务替换。
 */
@Component
public class MockGeoClient implements GeoClient {

    private record Landmark(double lng, double lat, String district, String road) {}

    private static final List<Landmark> LANDMARKS = List.of(
            new Landmark(113.9500, 22.5400, "南山区", "科技园南区"),
            new Landmark(114.0600, 22.5500, "福田区", "中心三路"),
            new Landmark(114.1300, 22.5480, "罗湖区", "东门中路"),
            new Landmark(113.8800, 22.5600, "宝安区", "新安一路"),
            new Landmark(114.0300, 22.6200, "龙华区", "人民北路"),
            new Landmark(114.2500, 22.7200, "龙岗区", "龙翔大道"),
            new Landmark(114.2300, 22.5500, "盐田区", "深盐路")
    );

    @Override
    public Result reverse(BigDecimal lng, BigDecimal lat) {
        double x = lng.doubleValue();
        double y = lat.doubleValue();
        Landmark nearest = LANDMARKS.get(0);
        double best = Double.MAX_VALUE;
        for (Landmark lm : LANDMARKS) {
            double distance = Math.hypot(x - lm.lng(), y - lm.lat());
            if (distance < best) {
                best = distance;
                nearest = lm;
            }
        }
        int no = 1 + (int) (Math.abs(x * 1000.0 + y * 1000.0)) % 200;
        String address = "深圳市" + nearest.district() + nearest.road() + no + "号";
        return new Result(nearest.district(), address);
    }
}
