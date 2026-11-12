package com.store.management.service;

import com.store.management.dto.CategoryRequest;
import com.store.management.dto.CategoryResponse;
import com.store.management.entity.Category;
import com.store.management.exception.DuplicateResourceException;
import com.store.management.exception.ResourceNotFoundException;
import com.store.management.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private CategoryService categoryService;

    private static Category category(Long id, String name) {
        Category c = new Category();
        c.setId(id);
        c.setName(name);
        return c;
    }

    @Test
    void createSavesCategory() {
        when(categoryRepository.existsByNameIgnoreCase("Electronics")).thenReturn(false);
        when(categoryRepository.saveAndFlush(any(Category.class))).thenAnswer(inv -> {
            Category c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        CategoryResponse response = categoryService.create(new CategoryRequest(" Electronics ", "Gadgets"));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Electronics");
    }

    @Test
    void createRejectsDuplicateName() {
        when(categoryRepository.existsByNameIgnoreCase("Electronics")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.create(new CategoryRequest("Electronics", null)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(categoryRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateChangesName() {
        Category existing = category(1L, "Old");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("New", 1L)).thenReturn(false);
        when(categoryRepository.saveAndFlush(existing)).thenReturn(existing);

        assertThat(categoryService.update(1L, new CategoryRequest("New", "d")).name()).isEqualTo("New");
    }

    @Test
    void updateRejectsNameOfAnotherCategory() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1L, "Old")));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("Taken", 1L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.update(1L, new CategoryRequest("Taken", null)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(categoryRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.findById(7L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(categoryRepository.existsById(7L)).thenReturn(false);

        assertThatThrownBy(() -> categoryService.delete(7L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
