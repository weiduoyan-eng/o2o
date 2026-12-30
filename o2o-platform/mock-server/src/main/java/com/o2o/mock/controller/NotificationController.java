package com.o2o.mock.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.mock.MockData;
import com.o2o.mock.Scenario;
import com.o2o.mock.ScenarioHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 消息通知：语音外呼与站内信
 */
@RestController
@RequestMapping("/api/v1")
public class NotificationController {

    private final MockData data;
    private final ScenarioHelper scenario;

    public NotificationController(MockData data, ScenarioHelper scenario) {
        this.data = data;
        this.scenario = scenario;
    }

    @PostMapping("/voice-calls")
    public ApiResponse<Map<String, Object>> voiceCall(@RequestBody(required = false) Map<String, Object> body,
                                                       HttpServletRequest request) {
        scenario.check(request, Scenario.TIMEOUT, Scenario.UNAVAILABLE, Scenario.BIZ_ERROR);
        require(body, "phone", "warehouseId", "orderNo");
        return ApiResponse.ok(data.example("postV1VoiceCalls","orderNo",body.get("orderNo"),"warehouseId",body.get("warehouseId")));
    }

    @GetMapping("/voice-calls/{id}")
    public ApiResponse<Map<String, Object>> voiceCallStatus(@PathVariable String id) {
        return ApiResponse.ok(data.example("getV1VoiceCallsId","id",id));
    }

    @PostMapping("/notifications")
    public ApiResponse<Map<String, Object>> notify(@RequestBody(required = false) Map<String, Object> body) {
        require(body, "userId", "template");
        return ApiResponse.ok(data.writeExample("postV1Notifications",body));
    }

    private void require(Map<String, Object> body, String... fields) {
        if (body == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "request body is required");
        }
        for (String field : fields) {
            if (!body.containsKey(field) || body.get(field) == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, field + " is required");
            }
        }
    }
}
