package com.store.management.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.store.management.dto.ProductRequest;
import com.store.management.dto.ProductResponse;
import com.store.management.dto.StockAvailabilityResponse;
import com.store.management.dto.StockUpdateRequest;
import com.store.management.exception.DuplicateResourceException;
import com.store.management.exception.InsufficientStockException;
import com.store.management.exception.ResourceNotFoundException;
import com.store.management.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProductService productService;

    private static ProductResponse sample(int quantity) {
        Instant now = Instant.parse("2026-01-15T10:15:30Z");
        return new ProductResponse(1L, "Wireless Mouse", "desc", "MOUSE-001", "Electronics",
                new BigDecimal("24.99"), quantity, now, now);
    }

    private static ProductRequest validRequest() {
        return new ProductRequest("Wireless Mouse", "desc", "MOUSE-001", "Electronics",
                new BigDecimal("24.99"), 10);
    }

    @Test
    void getAllReturnsProducts() throws Exception {
        when(productService.findAll("mouse", null)).thenReturn(List.of(sample(10)));

        mockMvc.perform(get("/api/products").param("name", "mouse"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("MOUSE-001"));
    }

    @Test
    void getByIdReturnsProduct() throws Exception {
        when(productService.findById(1L)).thenReturn(sample(10));

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Wireless Mouse"))
                .andExpect(jsonPath("$.price").value(24.99));
    }

    @Test
    void getByIdReturns404WhenMissing() throws Exception {
        when(productService.findById(42L)).thenThrow(new ResourceNotFoundException("Product", 42L));

        mockMvc.perform(get("/api/products/42"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Product not found with id 42"))
                .andExpect(jsonPath("$.path").value("/api/products/42"));
    }

    @Test
    void getByIdReturns400ForNonNumericId() throws Exception {
        mockMvc.perform(get("/api/products/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("'id'")));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(productService.create(any(ProductRequest.class))).thenReturn(sample(10));

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/products/1")))
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void createReturns400ForInvalidInput() throws Exception {
        ProductRequest invalid = new ProductRequest("", null, "bad sku!", null, new BigDecimal("-1"), -5);

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.sku").exists())
                .andExpect(jsonPath("$.fieldErrors.price").exists())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
        verifyNoInteractions(productService);
    }

    @Test
    void createReturns400ForMalformedJson() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("JSON")));
    }

    @Test
    void createReturns409ForDuplicateSku() throws Exception {
        when(productService.create(any(ProductRequest.class)))
                .thenThrow(new DuplicateResourceException("A product with SKU 'MOUSE-001' already exists"));

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void updateReturnsUpdatedProduct() throws Exception {
        when(productService.update(eq(1L), any(ProductRequest.class))).thenReturn(sample(10));

        mockMvc.perform(put("/api/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/products/1"))
                .andExpect(status().isNoContent());
        verify(productService).delete(1L);
    }

    @Test
    void deleteReturns404WhenMissing() throws Exception {
        doThrow(new ResourceNotFoundException("Product", 9L)).when(productService).delete(9L);

        mockMvc.perform(delete("/api/products/9"))
                .andExpect(status().isNotFound());
    }

    @Test
    void increaseStockReturnsProduct() throws Exception {
        when(productService.increaseStock(1L, 5)).thenReturn(sample(15));

        mockMvc.perform(post("/api/products/1/stock/increase")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockUpdateRequest(5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(15));
    }

    @Test
    void decreaseStockReturns409WhenInsufficient() throws Exception {
        when(productService.decreaseStock(1L, 50)).thenThrow(new InsufficientStockException(1L, 10, 50));

        mockMvc.perform(post("/api/products/1/stock/decrease")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockUpdateRequest(50))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Insufficient stock")));
    }

    @Test
    void stockChangeReturns400ForNonPositiveQuantity() throws Exception {
        mockMvc.perform(post("/api/products/1/stock/decrease")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockUpdateRequest(0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
        verifyNoInteractions(productService);
    }

    @Test
    void checkStockReturnsAvailability() throws Exception {
        when(productService.checkStock(1L, 5))
                .thenReturn(new StockAvailabilityResponse(1L, "Wireless Mouse", "MOUSE-001", 10, 5, true, true));

        mockMvc.perform(get("/api/products/1/stock").param("quantity", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(10))
                .andExpect(jsonPath("$.sufficient").value(true));
    }

    @Test
    void checkStockReturns400ForNonPositiveQuantity() throws Exception {
        mockMvc.perform(get("/api/products/1/stock").param("quantity", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
        verify(productService, org.mockito.Mockito.never()).checkStock(any(), anyInt());
    }
}
