package com.store.management.service;

import com.store.management.dto.ProductMapper;
import com.store.management.dto.ProductRequest;
import com.store.management.dto.ProductResponse;
import com.store.management.dto.StockAvailabilityResponse;
import com.store.management.entity.Product;
import com.store.management.exception.DuplicateResourceException;
import com.store.management.exception.InsufficientStockException;
import com.store.management.exception.InvalidRequestException;
import com.store.management.exception.ResourceNotFoundException;
import com.store.management.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ProductService {

    /** Upper bound for stock held for a single product. */
    public static final int MAX_STOCK = 1_000_000_000;

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Returns all products, optionally filtered by a partial name match and/or an exact category,
     * both case-insensitive.
     */
    public List<ProductResponse> findAll(String name, String category) {
        boolean hasName = StringUtils.hasText(name);
        boolean hasCategory = StringUtils.hasText(category);

        List<Product> products;
        if (hasName && hasCategory) {
            products = productRepository
                    .findByNameContainingIgnoreCaseAndCategoryIgnoreCaseOrderByIdAsc(name.trim(), category.trim());
        } else if (hasName) {
            products = productRepository.findByNameContainingIgnoreCaseOrderByIdAsc(name.trim());
        } else if (hasCategory) {
            products = productRepository.findByCategoryIgnoreCaseOrderByIdAsc(category.trim());
        } else {
            products = productRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        }
        return products.stream().map(ProductMapper::toResponse).toList();
    }

    public ProductResponse findById(Long id) {
        return ProductMapper.toResponse(getProduct(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        String sku = ProductMapper.normalizeSku(request.sku());
        if (sku != null && productRepository.existsBySku(sku)) {
            throw new DuplicateResourceException("A product with SKU '" + sku + "' already exists");
        }
        Product saved = productRepository.saveAndFlush(ProductMapper.toEntity(request));
        log.info("Created product id={} sku={}", saved.getId(), saved.getSku());
        return ProductMapper.toResponse(saved);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = getProduct(id);
        String sku = ProductMapper.normalizeSku(request.sku());
        if (sku != null && productRepository.existsBySkuAndIdNot(sku, id)) {
            throw new DuplicateResourceException("A product with SKU '" + sku + "' already exists");
        }
        ProductMapper.applyRequest(product, request);
        Product saved = productRepository.saveAndFlush(product);
        log.info("Updated product id={}", id);
        return ProductMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ResourceNotFoundException("Product", id);
        }
        productRepository.deleteById(id);
        log.info("Deleted product id={}", id);
    }

    /**
     * Reports stock for a product. When {@code requestedQuantity} is given, also reports
     * whether that many units are available.
     */
    public StockAvailabilityResponse checkStock(Long id, Integer requestedQuantity) {
        Product product = getProduct(id);
        int available = product.getQuantity();
        boolean sufficient = requestedQuantity == null ? available > 0 : available >= requestedQuantity;
        return new StockAvailabilityResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                available,
                requestedQuantity,
                available > 0,
                sufficient);
    }

    @Transactional
    public ProductResponse increaseStock(Long id, int amount) {
        requirePositive(amount);
        Product product = getProduct(id);
        long newQuantity = (long) product.getQuantity() + amount;
        if (newQuantity > MAX_STOCK) {
            throw new InvalidRequestException("Stock for a product cannot exceed " + MAX_STOCK + " units");
        }
        product.setQuantity((int) newQuantity);
        Product saved = productRepository.saveAndFlush(product);
        log.info("Increased stock of product id={} by {} to {}", id, amount, saved.getQuantity());
        return ProductMapper.toResponse(saved);
    }

    @Transactional
    public ProductResponse decreaseStock(Long id, int amount) {
        requirePositive(amount);
        Product product = getProduct(id);
        int available = product.getQuantity();
        if (available < amount) {
            throw new InsufficientStockException(id, available, amount);
        }
        product.setQuantity(available - amount);
        Product saved = productRepository.saveAndFlush(product);
        log.info("Decreased stock of product id={} by {} to {}", id, amount, saved.getQuantity());
        return ProductMapper.toResponse(saved);
    }

    private Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }

    private static void requirePositive(int amount) {
        if (amount <= 0) {
            throw new InvalidRequestException("Quantity must be greater than 0");
        }
    }
}
