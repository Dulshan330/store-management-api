package com.store.management.repository;

import com.store.management.entity.Category;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class CategoryRepositoryTest {

    @Autowired
    private CategoryRepository categoryRepository;

    private static Category category(String name) {
        Category c = new Category();
        c.setName(name);
        return c;
    }

    @Test
    void saveAndCheckNameCaseInsensitively() {
        Category saved = categoryRepository.saveAndFlush(category("Electronics"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(categoryRepository.existsByNameIgnoreCase("electronics")).isTrue();
        assertThat(categoryRepository.existsByNameIgnoreCaseAndIdNot("ELECTRONICS", saved.getId())).isFalse();
    }

    @Test
    void databaseRejectsDuplicateName() {
        categoryRepository.saveAndFlush(category("Books"));

        assertThatThrownBy(() -> categoryRepository.saveAndFlush(category("Books")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
