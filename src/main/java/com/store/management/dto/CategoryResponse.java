package com.store.management.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Category returned by the API")
public record CategoryResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Electronics") String name,
        @Schema(example = "Computers, accessories and gadgets") String description,
        @Schema(example = "2026-01-15T10:15:30Z") Instant createdAt
) {
}
