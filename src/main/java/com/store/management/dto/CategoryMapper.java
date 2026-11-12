package com.store.management.dto;

import com.store.management.entity.Category;

/**
 * Converts between category DTOs and the {@link Category} entity.
 */
public final class CategoryMapper {

    private CategoryMapper() {
    }

    public static Category toEntity(CategoryRequest request) {
        Category category = new Category();
        applyRequest(category, request);
        return category;
    }

    public static void applyRequest(Category category, CategoryRequest request) {
        category.setName(request.name().trim());
        category.setDescription(ProductMapper.trimToNull(request.description()));
    }

    public static CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getCreatedAt());
    }
}
