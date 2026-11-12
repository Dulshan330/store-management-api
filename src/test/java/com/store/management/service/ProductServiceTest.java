package com.store.management.service;

import com.store.management.dto.ProductRequest;
import com.store.management.dto.ProductResponse;
import com.store.management.dto.StockAvailabilityResponse;
import com.store.management.entity.Product;
import com.store.management.exception.DuplicateResourceException;
import com.store.management.exception.InsufficientStockException;
import com.store.management.exception.InvalidRequestException;
import com.store.management.exception.ResourceNotFoundException;
import com.store.management.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    private static Product product(Long id, String sku, int quantity) {
        Product p = new Product();
        p.setId(id);
        p.setName("Wireless Mouse");
        p.setSku(sku);
        p.setCategory("Electronics");
        p.setPrice(new BigDecimal("24.99"));
        p.setQuantity(quantity);
        return p;
    }

    private static ProductRequest request(String sku, int quantity) {
        return new ProductRequest("  Wireless Mouse ", "desc", sku, "Electronics",
                new BigDecimal("24.99"), quantity);
    }

    @Test
    void createSavesNormalizedProduct() {
        when(productRepository.existsBySku("MOUSE-001")).thenReturn(false);
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        ProductResponse response = productService.create(request(" mouse-001 ", 10));

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getSku()).isEqualTo("MOUSE-001");
        assertThat(captor.getValue().getName()).isEqualTo("Wireless Mouse");
        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.quantity()).isEqualTo(10);
    }

    @Test
    void createRejectsDuplicateSku() {
        when(productRepository.existsBySku("MOUSE-001")).thenReturn(true);

        assertThatThrownBy(() -> productService.create(request("MOUSE-001", 10)))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("MOUSE-001");
        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void createWithoutSkuSkipsDuplicateCheck() {
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse response = productService.create(request("  ", 1));

        assertThat(response.sku()).isNull();
        verify(productRepository, never()).existsBySku(any());
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product not found with id 99");
    }

    @Test
    void findAllWithoutFiltersReturnsEverything() {
        when(productRepository.findAll(any(Sort.class))).thenReturn(List.of(product(1L, "A", 1), product(2L, "B", 2)));

        assertThat(productService.findAll(null, " ")).hasSize(2);
    }

    @Test
    void findAllUsesNameAndCategoryFilters() {
        when(productRepository.findByNameContainingIgnoreCaseAndCategoryIgnoreCaseOrderByIdAsc("mouse", "Electronics"))
                .thenReturn(List.of(product(1L, "A", 1)));

        assertThat(productService.findAll(" mouse ", "Electronics")).hasSize(1);
    }

    @Test
    void updateAppliesChanges() {
        Product existing = product(1L, "OLD-SKU", 5);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.existsBySkuAndIdNot("NEW-SKU", 1L)).thenReturn(false);
        when(productRepository.saveAndFlush(existing)).thenReturn(existing);

        ProductResponse response = productService.update(1L, request("new-sku", 7));

        assertThat(response.sku()).isEqualTo("NEW-SKU");
        assertThat(response.quantity()).isEqualTo(7);
    }

    @Test
    void updateRejectsSkuUsedByAnotherProduct() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "OLD-SKU", 5)));
        when(productRepository.existsBySkuAndIdNot("TAKEN", 1L)).thenReturn(true);

        assertThatThrownBy(() -> productService.update(1L, request("TAKEN", 5)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(productRepository.existsById(5L)).thenReturn(false);

        assertThatThrownBy(() -> productService.delete(5L)).isInstanceOf(ResourceNotFoundException.class);
        verify(productRepository, never()).deleteById(any());
    }

    @Test
    void deleteRemovesExistingProduct() {
        when(productRepository.existsById(5L)).thenReturn(true);

        productService.delete(5L);

        verify(productRepository).deleteById(5L);
    }

    @Test
    void increaseStockAddsQuantity() {
        Product existing = product(1L, "SKU", 5);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.saveAndFlush(existing)).thenReturn(existing);

        assertThat(productService.increaseStock(1L, 10).quantity()).isEqualTo(15);
    }

    @Test
    void increaseStockRejectsOverflow() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "SKU", ProductService.MAX_STOCK)));

        assertThatThrownBy(() -> productService.increaseStock(1L, 1)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void decreaseStockSubtractsQuantity() {
        Product existing = product(1L, "SKU", 5);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.saveAndFlush(existing)).thenReturn(existing);

        assertThat(productService.decreaseStock(1L, 5).quantity()).isZero();
    }

    @Test
    void decreaseStockRejectsInsufficientStock() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "SKU", 3)));

        assertThatThrownBy(() -> productService.decreaseStock(1L, 4))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("available 3, requested 4");
        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void stockChangeRejectsNonPositiveAmount() {
        assertThatThrownBy(() -> productService.decreaseStock(1L, 0)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void checkStockReportsAvailability() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "SKU", 3)));

        StockAvailabilityResponse enough = productService.checkStock(1L, 3);
        StockAvailabilityResponse notEnough = productService.checkStock(1L, 4);

        assertThat(enough.sufficient()).isTrue();
        assertThat(enough.inStock()).isTrue();
        assertThat(notEnough.sufficient()).isFalse();
        assertThat(notEnough.availableQuantity()).isEqualTo(3);
    }
}
