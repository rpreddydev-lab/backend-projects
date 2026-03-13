package com.elasticsearch.service;

import com.elasticsearch.ElasticsearchIntegrationTestBase;
import com.elasticsearch.document.Product;
import com.elasticsearch.dto.ProductRequest;
import com.elasticsearch.dto.SearchResponse;
import com.elasticsearch.repository.ProductRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class ProductServiceTest extends ElasticsearchIntegrationTestBase {

    @Autowired ProductService productService;
    @Autowired ProductRepository productRepository;

    private static final List<ProductRequest> SAMPLE_PRODUCTS = List.of(
            req("Apple iPhone 15", "Latest Apple smartphone with A17 chip", "Electronics", 999.0, 50, List.of("phone", "apple"), true, 4.8),
            req("Samsung Galaxy S24", "Android flagship with AI features", "Electronics", 899.0, 30, List.of("phone", "samsung"), true, 4.7),
            req("Sony WH-1000XM5", "Best noise cancelling headphones", "Audio", 350.0, 20, List.of("headphones", "sony"), true, 4.9),
            req("Logitech MX Keys", "Premium wireless keyboard", "Peripherals", 100.0, 80, List.of("keyboard"), true, 4.5),
            req("Budget Laptop", "Entry level affordable laptop", "Computers", 450.0, 15, List.of("laptop"), false, 3.5)
    );

    @BeforeEach
    void setup() {
        productRepository.deleteAll();
        productService.bulkIndex(SAMPLE_PRODUCTS);
        try { Thread.sleep(1500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    @AfterEach
    void cleanup() {
        productRepository.deleteAll();
    }

    // ── CRUD ──────────────────────────────────────────────────────────────

    @Test
    void save_persistsProduct() {
        ProductRequest req = req("Test Product", "A test item", "Test", 9.99, 1,
                List.of("test"), true, 3.0);
        Product saved = productService.save(req);
        assertThat(saved.getId()).isNotBlank();
        assertThat(saved.getName()).isEqualTo("Test Product");
    }

    @Test
    void findById_returnsProduct() {
        Product saved = productService.save(
                req("Find Me", "desc", "Cat", 1.0, 1, List.of(), true, 1.0));
        try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        Optional<Product> found = productService.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Find Me");
    }

    @Test
    void update_changesFields() {
        Product saved = productService.save(
                req("Original", "desc", "Cat", 10.0, 1, List.of(), true, 3.0));
        try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }

        ProductRequest updated = req("Updated Name", "new desc", "Cat", 20.0, 2, List.of(), true, 4.0);
        Product result = productService.update(saved.getId(), updated);
        assertThat(result.getName()).isEqualTo("Updated Name");
        assertThat(result.getPrice()).isEqualTo(20.0);
    }

    @Test
    void delete_removesProduct() {
        Product saved = productService.save(
                req("Delete Me", "desc", "Cat", 1.0, 1, List.of(), true, 1.0));
        try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        productService.delete(saved.getId());
        try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        assertThat(productService.findById(saved.getId())).isEmpty();
    }

    @Test
    void findAll_returnsAllProducts() {
        List<Product> all = productService.findAll();
        assertThat(all).hasSizeGreaterThanOrEqualTo(5);
    }

    // ── Derived queries ───────────────────────────────────────────────────

    @Test
    void findByCategory_returnsCorrectResults() {
        List<Product> electronics = productService.findByCategory("Electronics");
        assertThat(electronics).hasSize(2)
                .extracting(Product::getCategory)
                .containsOnly("Electronics");
    }

    @Test
    void findByPriceRange_returnsInRange() {
        List<Product> inRange = productService.findByPriceRange(100.0, 500.0);
        assertThat(inRange).hasSizeGreaterThanOrEqualTo(2)
                .allMatch(p -> p.getPrice() >= 100.0 && p.getPrice() <= 500.0);
    }

    @Test
    void findByTag_returnsTaggedProducts() {
        List<Product> phones = productService.findByTag("phone");
        // Elasticsearch wildcard query on keyword field matches "phone" AND "headphones"
        assertThat(phones).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void findAvailable_returnsTrueOnly() {
        List<Product> available = productService.findAvailable();
        assertThat(available).allMatch(Product::getAvailable);
    }

    @Test
    void findAvailablePaged_paginates() {
        Page<Product> page = productService.findAvailablePaged(0, 2);
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(4);
    }

    // ── Full-text search ──────────────────────────────────────────────────

    @Test
    void search_findsMatchingDocuments() {
        SearchResponse<Product> response = productService.search("smartphone", 0, 10);
        assertThat(response.totalHits()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void search_noResults_returnsEmpty() {
        SearchResponse<Product> response = productService.search("xyznonexistent123", 0, 10);
        assertThat(response.totalHits()).isEqualTo(0);
    }

    @Test
    void advancedSearch_byCategory() {
        SearchResponse<Product> response = productService.advancedSearch(
                null, "Electronics", null, null, 0, 10);
        assertThat(response.totalHits()).isEqualTo(2);
    }

    @Test
    void advancedSearch_byCategoryAndPriceRange() {
        SearchResponse<Product> response = productService.advancedSearch(
                null, "Electronics", 800.0, 1000.0, 0, 10);
        assertThat(response.totalHits()).isEqualTo(2);
    }

    @Test
    void advancedSearch_byKeyword() {
        SearchResponse<Product> response = productService.advancedSearch(
                "headphones", null, null, null, 0, 10);
        assertThat(response.totalHits()).isGreaterThanOrEqualTo(1);
    }

    // ── Aggregations ──────────────────────────────────────────────────────

    @Test
    void aggregateByCategory_returnsCountsPerCategory() {
        Map<String, Long> counts = productService.aggregateByCategory();
        assertThat(counts).isNotEmpty();
        assertThat(counts).containsKey("Electronics");
        assertThat(counts.get("Electronics")).isEqualTo(2L);
    }

    // ── Bulk indexing ──────────────────────────────────────────────────────

    @Test
    void bulkIndex_indexesAllDocuments() {
        productRepository.deleteAll();
        List<ProductRequest> batch = List.of(
                req("Bulk A", "desc", "BulkCat", 10.0, 1, List.of(), true, 3.0),
                req("Bulk B", "desc", "BulkCat", 20.0, 2, List.of(), true, 4.0),
                req("Bulk C", "desc", "BulkCat", 30.0, 3, List.of(), false, 2.0)
        );
        productService.bulkIndex(batch);
        try { Thread.sleep(1500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        assertThat(productRepository.count()).isEqualTo(3);
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private static ProductRequest req(String name, String desc, String cat,
                                       double price, int stock, List<String> tags,
                                       boolean available, double rating) {
        return new ProductRequest(name, desc, cat, price, stock, tags,
                available, LocalDate.now(), rating);
    }
}
