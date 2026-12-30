package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.VoiceCallRequest;
import com.o2o.trade.dto.VoiceCallResponse;
import com.o2o.trade.service.VoiceCallService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/voice-calls · 消息通知 · 发起语音外呼（仓库接单超时提醒）
 */
@RestController
@RequestMapping("/api/v1")
public class VoiceCallController {

    private final VoiceCallService voiceCallService;

    public VoiceCallController(VoiceCallService voiceCallService) {
        this.voiceCallService = voiceCallService;
    }

    @PostMapping("/voice-calls")
    @RequireRole({Role.HQ, Role.WAREHOUSE})
    public ApiResponse<VoiceCallResponse> create(@RequestBody(required = false) VoiceCallRequest request,
                                                 HttpServletRequest httpRequest) {
        return ApiResponse.ok(voiceCallService.call(request, httpRequest.getHeader("Idempotency-Key")));
    }

    /** GET /api/v1/voice-calls/{id} · 查询语音外呼结果（支持 VC-... 外呼单号或数字主键） */
    @GetMapping("/voice-calls/{id}")
    @RequireRole({Role.HQ, Role.WAREHOUSE})
    public ApiResponse<VoiceCallResponse> detail(@PathVariable String id) {
        return ApiResponse.ok(voiceCallService.get(id));
    }
}
