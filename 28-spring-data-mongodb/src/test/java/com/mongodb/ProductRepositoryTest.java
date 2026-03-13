package com.mongodb;

import com.mongodb.model.Category;
import com.mongodb.model.Product;
import com.mongodb.model.Review;
import com.mongodb.model.Tag;
import com.mongodb.repository.ProductRepository;
import com.mongodb.repository.TagRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ProductRepositoryTest — verifies MongoRepository derived queries and @Query methods
 * against a real MongoDB instance via Testcontainers.
 *
 * Tests cover:
 * - CRUD operations
 * - Derived query methods (findBySku, findByCategoryCode, findByPriceBetween …)
 * - @Query JSON filter methods (findAffordableInStock, findByCategoryAndPriceRange)
 * - Embedded document queries (reviews.$elemMatch)
 * - Pagination and sorting
 * - @DBRef resolution (tags)
 * - Auditing (@CreatedDate, @LastModifiedDate)
 */
class ProductRepositoryTest extends MongoTestBase {

    @Autowired ProductRepository productRepository;
    @Autowired TagRepository tagRepository;

    private Product laptop;
    private Product mouse;
    private Product keyboard;

    @BeforeEach
    void setUp() {
        Category electronics = new Category("Electronics", "ELECTRONICS");
        Category peripherals  = new Category("Peripherals",  "PERIPHERALS");

        laptop   = productRepository.save(new Product("MacBook Pro", "Powerful laptop",       "SKU-001", new BigDecimal("1999.99"), 10, electronics));
        mouse    = productRepository.save(new Product("Wireless Mouse", "Ergonomic mouse",    "SKU-002", new BigDecimal("49.99"),   50, peripherals));
        keyboard = productRepository.save(new Product("Mechanical Keyboard", "RGB keyboard",  "SKU-003", new BigDecimal("149.99"),  25, peripherals));
    }

    // ─── CRUD ─────────────────────────────────────────────────────────────────

    @Test
    void save_and_findById() {
        Optional<Product> found = productRepository.findById(laptop.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("MacBook Pro");
    }

    @Test
    void findBySku_returnsCorrectProduct() {
        Optional<Product> found = productRepository.findBySku("SKU-002");
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Wireless Mouse");
    }

    @Test
    void existsBySku_returnsTrue_whenExists() {
        assertThat(productRepository.existsBySku("SKU-001")).isTrue();
        assertThat(productRepository.existsBySku("SKU-999")).isFalse();
    }

    // ─── Derived queries ──────────────────────────────────────────────────────

    @Test
    void findByCategoryCode_returnsMatchingProducts() {
        List<Product> peripheralProducts = productRepository.findByCategoryCode("PERIPHERALS");
        assertThat(peripheralProducts).hasSize(2)
                .extracting(Product::getSku)
                .containsExactlyInAnyOrder("SKU-002", "SKU-003");
    }

    @Test
    void findByPriceBetween_returnsCorrectRange() {
        List<Product> result = productRepository.findByPriceBetween(
                new BigDecimal("40"), new BigDecimal("200"));
        assertThat(result).hasSize(2)
                .extracting(Product::getSku)
                .containsExactlyInAnyOrder("SKU-002", "SKU-003");
    }

    @Test
    void findByStockLessThan_returnsLowStockItems() {
        // laptop has 10 stock, mouse 50, keyboard 25 — threshold 15 → only laptop
        List<Product> lowStock = productRepository.findByStockLessThan(15);
        assertThat(lowStock).hasSize(1);
        assertThat(lowStock.get(0).getSku()).isEqualTo("SKU-001");
    }

    @Test
    void countByCategoryCode_returnsCorrectCount() {
        assertThat(productRepository.countByCategoryCode("PERIPHERALS")).isEqualTo(2);
        assertThat(productRepository.countByCategoryCode("ELECTRONICS")).isEqualTo(1);
    }

    @Test
    void findByCategoryCodeOrderByPriceDesc_returnsSorted() {
        List<Product> sorted = productRepository.findByCategoryCodeOrderByPriceDesc("PERIPHERALS");
        assertThat(sorted).hasSize(2);
        assertThat(sorted.get(0).getPrice())
                .isGreaterThan(sorted.get(1).getPrice());
    }

    // ─── @Query methods ───────────────────────────────────────────────────────

    @Test
    void findAffordableInStock_filtersCorrectly() {
        List<Product> affordable = productRepository.findAffordableInStock(new BigDecimal("200"));
        // mouse (49.99) and keyboard (149.99) are under 200 and in stock
        assertThat(affordable).hasSize(2);
        assertThat(affordable).extracting(Product::getSku)
                .containsExactlyInAnyOrder("SKU-002", "SKU-003");
    }

    @Test
    void findByCategoryAndPriceRange_returnsFiltered() {
        List<Product> result = productRepository.findByCategoryAndPriceRange(
                "PERIPHERALS", new BigDecimal("40"), new BigDecimal("60"));
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSku()).isEqualTo("SKU-002");
    }

    // ─── Embedded reviews ─────────────────────────────────────────────────────

    @Test
    void findByMinReviewRating_queriesEmbeddedArray() {
        laptop.addReview(new Review("user@test.com", "Alice", 5, "Excellent!"));
        mouse.addReview(new Review("user2@test.com", "Bob",   2, "Average"));
        productRepository.save(laptop);
        productRepository.save(mouse);

        List<Product> highRated = productRepository.findByMinReviewRating(4);
        assertThat(highRated).hasSize(1);
        assertThat(highRated.get(0).getSku()).isEqualTo("SKU-001");
    }

    // ─── @DBRef resolution ────────────────────────────────────────────────────

    @Test
    void addTag_storesDBRef_andResolvesOnRead() {
        Tag tag = tagRepository.save(new Tag("Spring Boot", "spring-boot"));
        laptop.addTag(tag);
        productRepository.save(laptop);

        Product found = productRepository.findBySku("SKU-001").orElseThrow();
        assertThat(found.getTags()).hasSize(1);
        assertThat(found.getTags().get(0).getSlug()).isEqualTo("spring-boot");
    }

    // ─── Pagination ───────────────────────────────────────────────────────────

    @Test
    void findAll_pageable_returnsCorrectPage() {
        Page<Product> page = productRepository.findAll(
                PageRequest.of(0, 2, Sort.by("name")));
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(page.getContent()).hasSize(2);
    }

    @Test
    void findByCategoryCode_pageable_returnsPagedResults() {
        Page<Product> page = productRepository.findByCategoryCode(
                "PERIPHERALS", PageRequest.of(0, 1));
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).hasSize(1);
    }

    // ─── Auditing ─────────────────────────────────────────────────────────────

    @Test
    void createdAt_isPopulatedByAuditing() {
        assertThat(laptop.getCreatedAt()).isNotNull();
    }
}
