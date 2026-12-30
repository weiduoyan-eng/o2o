package com.o2o.geo.service;

import com.o2o.geo.dto.NearbyResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 附近仓库列表（含营业状态），用于定位栏切换。
 * 与选仓不同：不过滤库存与围栏，保留 BUSY 仓以便前端展示状态；按距离升序返回。
 */
@Service
public class NearbyWarehouseService {

    private final JdbcTemplate jdbc;

    public NearbyWarehouseService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public NearbyResponse nearby(BigDecimal lng, BigDecimal lat, int radius) {
        LocalTime now = LocalTime.now();
        Map<Long, String> districts = new HashMap<>();
        jdbc.query("SELECT warehouse_id, district FROM t_fence WHERE enabled = 1 AND deleted = 0",
                (RowCallbackHandler) rs -> districts.putIfAbsent(rs.getLong("warehouse_id"), rs.getString("district")));

        List<Map.Entry<Double, NearbyResponse.WarehouseItem>> items = new ArrayList<>();
        jdbc.query("SELECT id, name, lng, lat, business_hours, status, phone, address "
                        + "FROM t_warehouse WHERE deleted = 0 AND audit_result = 'PASS' "
                        + "AND status IN ('ONLINE', 'BUSY')",
                (RowCallbackHandler) rs -> {
                    double distanceM = WarehouseRouteService.haversineMeters(
                            lng.doubleValue(), lat.doubleValue(),
                            rs.getBigDecimal("lng").doubleValue(), rs.getBigDecimal("lat").doubleValue());
                    if (distanceM > radius) {
                        return;
                    }
                    String status = rs.getString("status");
                    String hours = rs.getString("business_hours");
                    boolean open = WarehouseRouteService.isOpen(hours, now);
                    long id = rs.getLong("id");
                    items.add(Map.entry(distanceM, new NearbyResponse.WarehouseItem(
                            String.valueOf(id),
                            rs.getString("name"),
                            Math.round(distanceM / 100.0) / 10.0,
                            status,
                            hours,
                            open,
                            rs.getString("address"),
                            rs.getString("phone"),
                            districts.get(id),
                            "ONLINE".equals(status) && open
                    )));
                });

        List<NearbyResponse.WarehouseItem> sorted = items.stream()
                .sorted(Comparator.comparingDouble(Map.Entry::getKey))
                .map(Map.Entry::getValue)
                .toList();
        return new NearbyResponse(sorted.size(), sorted);
    }
}
