package com.o2o.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * POST /api/v1/referral/bind 请求体
 */
public record ReferralBindRequest(
        @NotBlank(message = "referrerId is required")
        String referrerId,

        @Pattern(regexp = "^(SOLAR_CODE|POSTER|SHARE)?$", message = "source must be SOLAR_CODE/POSTER/SHARE")
        String source
) {}
