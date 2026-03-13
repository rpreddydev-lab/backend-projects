package com.testcontainers.service;

import com.testcontainers.domain.Product;
import com.testcontainers.domain.ProductRepository;
import com.testcontainers.dto.ProductRequest;
import com.testcontainers.dto.ProductResponse;
import com.testcontainers.exception.DuplicateProductNameException;
import com.testcontainers.exception.ProductNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    public List<ProductResponse> findAll() {
        log.debug("Fetching all products");
        return productRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public ProductResponse findById(Long id) {
        log.debug("Fetching product by id: {}", id);
        return productRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    public List<ProductResponse> findByMaxPrice(BigDecimal maxPrice) {
        log.debug("Fetching products with price <= {}", maxPrice);
        return productRepository.findByPriceLessThanEqual(maxPrice).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<ProductResponse> findInStock() {
        log.debug("Fetching in-stock products");
        return productRepository.findByStockGreaterThan(0).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<ProductResponse> findOutOfStock() {
        log.debug("Fetching out-of-stock products");
        return productRepository.findOutOfStock().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        log.info("Creating product: {}", request.getName());
        if (productRepository.existsByName(request.getName())) {
            throw new DuplicateProductNameException(request.getName());
        }
        Product product = Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .stock(request.getStock())
                .build();
        Product saved = productRepository.save(product);
        log.info("Created product with id: {}", saved.getId());
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        log.info("Updating product id: {}", id);
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));

        if (!product.getName().equals(request.getName())
                && productRepository.existsByName(request.getName())) {
            throw new DuplicateProductNameException(request.getName());
        }

        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStock(request.getStock());

        return toResponse(productRepository.save(product));
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting product id: {}", id);
        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }
        productRepository.deleteById(id);
    }

    private ProductResponse toResponse(Product p) {
        return ProductResponse.builder()
                .id(p.getId())
                .name(p.getName())
                .description(p.getDescription())
                .price(p.getPrice())
                .stock(p.getStock())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }
}
