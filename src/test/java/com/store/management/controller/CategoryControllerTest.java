package com.store.management.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.store.management.dto.CategoryRequest;
import com.store.management.dto.CategoryResponse;
import com.store.management.exception.DuplicateResourceException;
import com.store.management.exception.ResourceNotFoundException;
import com.store.management.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CategoryController.class)
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CategoryService categoryService;

    private static CategoryResponse sample() {
        return new CategoryResponse(1L, "Electronics", "Gadgets", Instant.parse("2026-01-15T10:15:30Z"));
    }

    @Test
    void getAllReturnsCategories() throws Exception {
        when(categoryService.findAll()).thenReturn(List.of(sample()));

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Electronics"));
    }

    @Test
    void getByIdReturns404WhenMissing() throws Exception {
        when(categoryService.findById(5L)).thenThrow(new ResourceNotFoundException("Category", 5L));

        mockMvc.perform(get("/api/categories/5"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Category not found with id 5"));
    }

    @Test
    void createReturns201() throws Exception {
        when(categoryService.create(any(CategoryRequest.class))).thenReturn(sample());

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CategoryRequest("Electronics", "Gadgets"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void createReturns400WhenNameBlank() throws Exception {
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CategoryRequest(" ", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").value("Name is required"));
        verifyNoInteractions(categoryService);
    }

    @Test
    void createReturns409WhenDuplicate() throws Exception {
        when(categoryService.create(any(CategoryRequest.class)))
                .thenThrow(new DuplicateResourceException("A category named 'Electronics' already exists"));

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CategoryRequest("Electronics", null))))
                .andExpect(status().isConflict());
    }

    @Test
    void updateReturnsCategory() throws Exception {
        when(categoryService.update(eq(1L), any(CategoryRequest.class))).thenReturn(sample());

        mockMvc.perform(put("/api/categories/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CategoryRequest("Electronics", "Gadgets"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Electronics"));
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/categories/1"))
                .andExpect(status().isNoContent());
        verify(categoryService).delete(1L);
    }
}
