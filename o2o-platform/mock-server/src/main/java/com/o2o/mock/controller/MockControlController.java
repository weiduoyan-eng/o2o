package com.o2o.mock.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.JwtUtil;
import com.o2o.common.Role;
import com.o2o.mock.Scenario;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Mock 环境自检与调试入口（不对外暴露）
 */
@RestController
@RequestMapping("/mock")
public class MockControlController {

    private final JwtUtil jwtUtil;

    public MockControlController(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.ok(Map.of(
                "status", "UP",
                "service", "o2o-mock-server",
                "version", "1.2.0",
                "contract", "OpenAPI 3.0.3",
                "routeCount", 56
        ));
    }

    @GetMapping("/scenarios")
    public ApiResponse<List<Map<String, Object>>> scenarios() {
        List<Map<String, Object>> list = Arrays.stream(Scenario.values())
                .filter(s -> s != Scenario.SUCCESS)
                .map(s -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("headerValue", s.getAlias());
                    item.put("errorCode", s.getErrorCode() == null ? null : s.getErrorCode().getCode());
                    item.put("message", s.getMessage());
                    return item;
                })
                .toList();
        return ApiResponse.ok(list);
    }

    /**
     * 生成测试用 JWT，方便联调受保护接口。
     * GET /mock/token?role=HQ&userId=U10001
     */
    @GetMapping("/token")
    public ApiResponse<Map<String, Object>> token(
            @RequestParam(defaultValue = "CONSUMER") String role,
            @RequestParam(defaultValue = "U10001") String userId) {
        Role parsed;
        try {
            parsed = Role.valueOf(role.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            parsed = Role.CONSUMER;
        }
        return ApiResponse.ok(Map.of(
                "token", jwtUtil.generate(userId, parsed),
                "role", parsed.name(),
                "userId", userId,
                "usage", "Authorization: Bearer <token>"
        ));
    }
}
