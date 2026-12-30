package com.o2o.catalog.service;

import com.o2o.catalog.dto.BannerResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 首屏焦点 Banner：按展示位置、上线状态与生效时间窗口过滤，按 sort_no 升序返回。
 */
@Service
public class BannerService {

    private final JdbcTemplate jdbc;

    public BannerService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<BannerResponse> list(String position) {
        return jdbc.query(
                "SELECT id, title, image_url, link FROM t_banner"
                        + " WHERE position = ? AND status = 'ONLINE'"
                        + " AND (valid_from IS NULL OR valid_from <= CURRENT_TIMESTAMP)"
                        + " AND (valid_to IS NULL OR valid_to >= CURRENT_TIMESTAMP)"
                        + " ORDER BY sort_no ASC, id ASC",
                (rs, n) -> new BannerResponse(
                        String.valueOf(rs.getLong("id")),
                        rs.getString("image_url"),
                        rs.getString("link"),
                        rs.getString("title")),
                position);
    }
}
