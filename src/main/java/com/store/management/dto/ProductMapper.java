package com.store.management.dto;

import com.store.management.entity.Product;

import java.util.Locale;

/**
 * Converts between product DTOs and the {@link Product} entity.
 */
public final class ProductMapper {

    private ProductMapper() {
    }

    public static Product toEntity(ProductRequest request) {
        Product product = new Product();
        applyRequest(product, request);
        return product;
    }

    public static void applyRequest(Product product, ProductRequest request) {
        product.setName(request.name().trim());
        product.setDescription(trimToNull(request.description()));
        product.setSku(normalizeSku(request.sku()));
        product.setCategory(trimToNull(request.category()));
        product.setPrice(request.price());
        product.setQuantity(request.quantity());
    }

    public static ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getSku(),
                product.getCategory(),
                product.getPrice(),
                product.getQuantity(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }

    /** SKUs are compared and stored trimmed and upper-cased; blank SKUs become null. */
    public static String normalizeSku(String sku) {
        String trimmed = trimToNull(sku);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
