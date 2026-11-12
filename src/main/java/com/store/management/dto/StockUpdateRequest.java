package com.store.management.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Amount by which to increase or decrease a product's stock")
public record StockUpdateRequest(
        @Schema(description = "Number of units (greater than 0)", example = "10", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Quantity is required")
        @Positive(message = "Quantity must be greater than 0")
        @Max(value = 1_000_000, message = "Quantity must be at most 1000000")
        Integer quantity
) {
}
