package com.store.management.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Stock availability for a product")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StockAvailabilityResponse(
        @Schema(example = "1") Long productId,
        @Schema(example = "Wireless Mouse") String name,
        @Schema(example = "MOUSE-WL-001") String sku,
        @Schema(description = "Units currently in stock", example = "50") int availableQuantity,
        @Schema(description = "Units requested (only when the 'quantity' parameter is supplied)", example = "5")
        Integer requestedQuantity,
        @Schema(description = "True when at least one unit is in stock", example = "true") boolean inStock,
        @Schema(description = "True when the available stock covers the requested quantity", example = "true")
        boolean sufficient
) {
}
