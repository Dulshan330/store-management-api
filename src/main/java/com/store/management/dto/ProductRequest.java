package com.store.management.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Payload used to create or update a product")
public record ProductRequest(

        @Schema(description = "Product name", example = "Wireless Mouse", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Name is required")
        @Size(max = 150, message = "Name must be at most 150 characters")
        String name,

        @Schema(description = "Product description", example = "2.4 GHz ergonomic wireless mouse")
        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        @Schema(description = "Unique stock keeping unit (stored in upper case)", example = "MOUSE-WL-001")
        @Size(max = 64, message = "SKU must be at most 64 characters")
        @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "SKU may contain only letters, digits, '-' and '_'")
        String sku,

        @Schema(description = "Category name", example = "Electronics")
        @Size(max = 100, message = "Category must be at most 100 characters")
        String category,

        @Schema(description = "Unit price (must be greater than 0)", example = "24.99", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Price is required")
        @Positive(message = "Price must be greater than 0")
        @Digits(integer = 10, fraction = 2, message = "Price must have at most 10 integer digits and 2 decimals")
        BigDecimal price,

        @Schema(description = "Quantity in stock (0 or more)", example = "50", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Quantity is required")
        @PositiveOrZero(message = "Quantity must be 0 or greater")
        @Max(value = 1_000_000, message = "Quantity must be at most 1000000")
        Integer quantity
) {
}
