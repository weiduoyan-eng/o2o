package com.o2o.catalog.controller;

import com.o2o.catalog.dto.GreetingCardRequest;
import com.o2o.catalog.dto.GreetingCardResponse;
import com.o2o.catalog.service.GreetingCardService;
import com.o2o.common.ApiResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/greeting-cards · C 端 · 需鉴权 · Idempotency-Key 必填
 */
@RestController
@RequestMapping("/api/v1/greeting-cards")
public class GreetingCardController {

    private final GreetingCardService greetingCardService;

    public GreetingCardController(GreetingCardService greetingCardService) {
        this.greetingCardService = greetingCardService;
    }

    @PostMapping
    public ApiResponse<GreetingCardResponse> submit(@RequestBody(required = false) GreetingCardRequest request) {
        return ApiResponse.ok(greetingCardService.submit(request));
    }
}
