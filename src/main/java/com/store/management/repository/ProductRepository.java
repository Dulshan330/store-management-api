package com.store.management.repository;

import com.store.management.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);

    List<Product> findByNameContainingIgnoreCaseOrderByIdAsc(String name);

    List<Product> findByCategoryIgnoreCaseOrderByIdAsc(String category);

    List<Product> findByNameContainingIgnoreCaseAndCategoryIgnoreCaseOrderByIdAsc(String name, String category);
}
