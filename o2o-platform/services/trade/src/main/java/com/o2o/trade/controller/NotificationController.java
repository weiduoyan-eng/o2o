package com.o2o.trade.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.NotificationRequest;
import com.o2o.trade.dto.NotificationResponse;
import com.o2o.trade.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/notifications · 消息通知 · 站内信 / 模板消息推送
 */
@RestController
@RequestMapping("/api/v1")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping("/notifications")
    @RequireRole({Role.HQ, Role.WAREHOUSE})
    public ApiResponse<NotificationResponse> send(@RequestBody(required = false) NotificationRequest request,
                                                  HttpServletRequest httpRequest) {
        return ApiResponse.ok(notificationService.send(request, httpRequest.getHeader("Idempotency-Key")));
    }
}
