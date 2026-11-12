package com.store.management.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Payload used to create or update a category")
public record CategoryRequest(

        @Schema(description = "Unique category name", example = "Electronics", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        @Schema(description = "Category description", example = "Computers, accessories and gadgets")
        @Size(max = 500, message = "Description must be at most 500 characters")
        String description
) {
}
