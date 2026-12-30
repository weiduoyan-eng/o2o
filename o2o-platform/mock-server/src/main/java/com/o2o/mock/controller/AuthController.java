package com.o2o.mock.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.JwtUtil;
import com.o2o.common.Role;
import com.o2o.common.UserContext;
import com.o2o.mock.MockData;
import com.o2o.mock.Scenario;
import com.o2o.mock.ScenarioHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 鉴权与归因：微信登录、刷新、用户档案、静默绑定、分享海报
 */
@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private final MockData data;
    private final Map<String, Map<String,Object>> bindings = new java.util.concurrent.ConcurrentHashMap<>();

    private Map<String,Object> bindOnce(String user, Object referrer) {
        return bindings.computeIfAbsent(user, id -> {
            var result = data.referralBind();
            result.put("referrerId", referrer);
            result.put("bindTime", java.time.LocalDateTime.now().toString());
            return result;
        });
    }
    private final ScenarioHelper scenario;
    private final JwtUtil jwtUtil;

    public AuthController(MockData data, ScenarioHelper scenario, JwtUtil jwtUtil) {
        this.data = data;
        this.scenario = scenario;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/auth/wx-login")
    public ApiResponse<Map<String, Object>> wxLogin(@RequestBody(required = false) Map<String, Object> body,
                                                     HttpServletRequest request) {
        scenario.check(request, Scenario.BIZ_ERROR, Scenario.TIMEOUT, Scenario.UNAVAILABLE);
        if (body == null || body.get("code") == null || String.valueOf(body.get("code")).isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "code is required");
        }
        Map<String, Object> result = new LinkedHashMap<>(data.loginData());
        if (body.containsKey("referrerId")) bindOnce(MockData.DEMO_USER_ID, body.get("referrerId"));
        result.put("token", jwtUtil.generate(String.valueOf(result.get("userId")), Role.CONSUMER));
        return ApiResponse.ok(result);
    }

    @PostMapping("/auth/refresh")
    public ApiResponse<Map<String, Object>> refresh(@RequestBody(required = false) Map<String, Object> body) {
        String userId = UserContext.userId();
        return ApiResponse.ok(Map.of(
                "token", jwtUtil.generate(userId, Role.CONSUMER), "userId",userId,
                "expiresIn", 7200
        ));
    }

    @GetMapping("/users/me")
    public ApiResponse<Map<String, Object>> me() {
        var result = data.userProfile();
        result.put("userId", UserContext.userId());
        var binding = bindings.get(UserContext.userId());
        if (binding != null) {
            result.put("referrerId",binding.get("referrerId"));
            result.put("bindTime",binding.get("bindTime"));
        }
        return ApiResponse.ok(result);
    }

    @PostMapping("/referral/bind")
    public ApiResponse<Map<String, Object>> bind(@RequestBody(required = false) Map<String, Object> body,
                                                  HttpServletRequest request) {
        scenario.check(request, Scenario.ALREADY_BOUND, Scenario.BIZ_ERROR);
        if (body == null || body.get("referrerId") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "referrerId is required");
        }
        return ApiResponse.ok(bindOnce(UserContext.userId(), body.get("referrerId")));
    }

    @PostMapping("/referral/poster")
    public ApiResponse<Map<String, Object>> poster(@RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest request) {
        scenario.check(request, Scenario.BIZ_ERROR, Scenario.TIMEOUT);
        if (body == null || body.get("scene") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "scene is required");
        }
        var poster = data.poster();
        String user = UserContext.userId();
        poster.put("qrScene","referrerId="+user);
        poster.put("shareUrl",org.springframework.web.util.UriComponentsBuilder.fromUriString("http://localhost:5173/")
                .queryParam("referrerId",user).build().encode().toUriString());
        return ApiResponse.ok(poster);
    }
}
