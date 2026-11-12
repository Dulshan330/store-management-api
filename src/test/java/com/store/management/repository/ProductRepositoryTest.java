package com.store.management.repository;

import com.store.management.entity.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    private Product mouse;

    private static Product product(String name, String sku, String category) {
        Product p = new Product();
        p.setName(name);
        p.setSku(sku);
        p.setCategory(category);
        p.setPrice(new BigDecimal("10.50"));
        p.setQuantity(5);
        return p;
    }

    @BeforeEach
    void setUp() {
        mouse = productRepository.saveAndFlush(product("Wireless Mouse", "MOUSE-001", "Electronics"));
        productRepository.saveAndFlush(product("Gaming Mouse Pad", "PAD-001", "Accessories"));
        productRepository.saveAndFlush(product("USB Keyboard", "KEY-001", "Electronics"));
    }

    @Test
    void saveAssignsIdAndTimestamps() {
        assertThat(mouse.getId()).isNotNull();
        assertThat(mouse.getCreatedAt()).isNotNull();
        assertThat(mouse.getUpdatedAt()).isNotNull();
        assertThat(productRepository.findById(mouse.getId())).isPresent();
    }

    @Test
    void searchByNameIsCaseInsensitiveAndPartial() {
        assertThat(productRepository.findByNameContainingIgnoreCaseOrderByIdAsc("MOUSE"))
                .extracting(Product::getSku)
                .containsExactly("MOUSE-001", "PAD-001");
    }

    @Test
    void filterByCategoryIsCaseInsensitive() {
        assertThat(productRepository.findByCategoryIgnoreCaseOrderByIdAsc("electronics"))
                .extracting(Product::getSku)
                .containsExactly("MOUSE-001", "KEY-001");
    }

    @Test
    void searchByNameAndCategory() {
        assertThat(productRepository.findByNameContainingIgnoreCaseAndCategoryIgnoreCaseOrderByIdAsc("mouse", "Electronics"))
                .extracting(Product::getSku)
                .containsExactly("MOUSE-001");
    }

    @Test
    void existsBySkuChecks() {
        assertThat(productRepository.existsBySku("MOUSE-001")).isTrue();
        assertThat(productRepository.existsBySku("NOPE")).isFalse();
        assertThat(productRepository.existsBySkuAndIdNot("MOUSE-001", mouse.getId())).isFalse();
    }

    @Test
    void databaseRejectsDuplicateSku() {
        assertThatThrownBy(() -> productRepository.saveAndFlush(product("Other", "MOUSE-001", null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsNegativeQuantity() {
        Product invalid = product("Broken", "BROKEN-1", null);
        invalid.setQuantity(-1);

        assertThatThrownBy(() -> productRepository.saveAndFlush(invalid))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deleteRemovesProduct() {
        productRepository.deleteById(mouse.getId());
        productRepository.flush();

        assertThat(productRepository.findById(mouse.getId())).isEmpty();
    }
}
