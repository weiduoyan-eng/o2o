package com.o2o.catalog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * POST /api/v1/cart/topup-suggest 请求体。
 */
public record TopupSuggestRequest(
        @NotEmpty(message = "items is required") @Valid List<CartItem> items,
        @NotBlank(message = "warehouseId is required") String warehouseId
) {
    public record CartItem(
            @NotBlank(message = "skuId is required") String skuId,
            @NotNull(message = "qty is required") @Min(value = 1, message = "qty must be >= 1") Integer qty
    ) {}
}
