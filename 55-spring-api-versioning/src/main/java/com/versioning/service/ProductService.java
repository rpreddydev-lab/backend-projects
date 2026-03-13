package com.versioning.service;

import com.versioning.domain.Product;
import com.versioning.domain.ProductRepository;
import com.versioning.dto.*;
import com.versioning.exception.ProductNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    // ─── V1 ──────────────────────────────────────────────────────
    public List<ProductResponseV1> findAllV1() {
        return productRepository.findAll().stream().map(this::toV1).toList();
    }

    public ProductResponseV1 findByIdV1(Long id) {
        return toV1(find(id));
    }

    // ─── V2 ──────────────────────────────────────────────────────
    public List<ProductResponseV2> findAllV2() {
        return productRepository.findAll().stream().map(this::toV2).toList();
    }

    public ProductResponseV2 findByIdV2(Long id) {
        return toV2(find(id));
    }

    // ─── V3 ──────────────────────────────────────────────────────
    public List<ProductResponseV3> findAllV3() {
        return productRepository.findAll().stream().map(this::toV3).toList();
    }

    public ProductResponseV3 findByIdV3(Long id) {
        return toV3(find(id));
    }

    // ─── Commands ────────────────────────────────────────────────
    @Transactional
    public ProductResponseV3 create(ProductRequest request) {
        Product product = Product.builder()
                .name(request.getName())
                .price(request.getPrice())
                .category(request.getCategory())
                .description(request.getDescription())
                .tags(request.getTags())
                .build();
        return toV3(productRepository.save(product));
    }

    @Transactional
    public void delete(Long id) {
        find(id);
        productRepository.deleteById(id);
    }

    // ─── Mappers ─────────────────────────────────────────────────
    private Product find(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    private ProductResponseV1 toV1(Product p) {
        return ProductResponseV1.builder()
                .id(p.getId())
                .name(p.getName())
                .price(p.getPrice())
                .build();
    }

    private ProductResponseV2 toV2(Product p) {
        return ProductResponseV2.builder()
                .id(p.getId())
                .name(p.getName())
                .price(p.getPrice())
                .category(p.getCategory())
                .build();
    }

    private ProductResponseV3 toV3(Product p) {
        List<String> tagList = (p.getTags() != null && !p.getTags().isBlank())
                ? Arrays.asList(p.getTags().split("\\s*,\\s*"))
                : List.of();
        return ProductResponseV3.builder()
                .id(p.getId())
                .name(p.getName())
                .price(p.getPrice())
                .category(p.getCategory())
                .description(p.getDescription())
                .tags(tagList)
                .build();
    }
}
