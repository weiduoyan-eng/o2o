package com.o2o.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * POST /api/v1/referral/poster 请求体
 */
public record PosterRequest(
        String productId,

        @NotBlank(message = "scene is required")
        @Pattern(regexp = "^(HOME|PRODUCT|GIFT)$", message = "scene must be HOME/PRODUCT/GIFT")
        String scene
) {}
