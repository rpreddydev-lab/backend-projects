package com.elasticsearch.repository;

import com.elasticsearch.ElasticsearchIntegrationTestBase;
import com.elasticsearch.document.Product;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class ProductRepositoryTest extends ElasticsearchIntegrationTestBase {

    @Autowired ProductRepository productRepository;
    @Autowired ElasticsearchOperations elasticsearchOperations;

    @BeforeEach
    void setup() {
        productRepository.deleteAll();
        productRepository.saveAll(List.of(
                product("1", "Apple iPhone 15", "Latest smartphone", "Electronics", 999.0, 50, List.of("phone", "apple"), true, 4.8),
                product("2", "Samsung Galaxy S24", "Android flagship", "Electronics", 899.0, 30, List.of("phone", "samsung"), true, 4.7),
                product("3", "Sony WH-1000XM5", "Noise cancelling headphones", "Audio", 350.0, 20, List.of("headphones", "sony"), true, 4.9),
                product("4", "Mechanical Keyboard", "RGB backlit keyboard", "Peripherals", 120.0, 100, List.of("keyboard", "gaming"), true, 4.3),
                product("5", "Budget Laptop", "Entry level laptop", "Computers", 450.0, 15, List.of("laptop"), false, 3.5)
        ));
        // Give Elasticsearch a moment to index
        try { Thread.sleep(1000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    @AfterEach
    void cleanup() {
        productRepository.deleteAll();
    }

    @Test
    void save_andFindById() {
        Optional<Product> found = productRepository.findById("1");
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Apple iPhone 15");
    }

    @Test
    void findByCategory_returnsMatchingDocuments() {
        List<Product> electronics = productRepository.findByCategory("Electronics");
        assertThat(electronics).hasSize(2)
                .extracting(Product::getCategory)
                .containsOnly("Electronics");
    }

    @Test
    void findByAvailable_true() {
        List<Product> available = productRepository.findByAvailable(true);
        assertThat(available).hasSize(4);
    }

    @Test
    void findByAvailable_false() {
        List<Product> unavailable = productRepository.findByAvailable(false);
        assertThat(unavailable).hasSize(1);
        assertThat(unavailable.get(0).getName()).isEqualTo("Budget Laptop");
    }

    @Test
    void findByPriceBetween_returnsCorrectRange() {
        List<Product> inRange = productRepository.findByPriceBetween(100.0, 500.0);
        assertThat(inRange).hasSizeGreaterThanOrEqualTo(2);
        assertThat(inRange).allMatch(p -> p.getPrice() >= 100.0 && p.getPrice() <= 500.0);
    }

    @Test
    void findByCategoryAndPriceLessThanEqual() {
        List<Product> result = productRepository.findByCategoryAndPriceLessThanEqual("Electronics", 950.0);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Samsung Galaxy S24");
    }

    @Test
    void findByTagsContaining_returnsTaggedProducts() {
        List<Product> phones = productRepository.findByTagsContaining("phone");
        // Elasticsearch wildcard query on keyword field matches "phone" AND "headphones"
        // (which contains "phone" as substring), so assert at least 2 results.
        assertThat(phones).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void findByRatingGreaterThanEqual() {
        List<Product> highRated = productRepository.findByRatingGreaterThanEqual(4.7);
        assertThat(highRated).hasSize(3)
                .allMatch(p -> p.getRating() >= 4.7);
    }

    @Test
    void findByNameContaining_withPagination() {
        Page<Product> page = productRepository.findByNameContaining("phone",
                PageRequest.of(0, 10));
        assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void findByAvailableTrue_withPagination() {
        Page<Product> page = productRepository.findByAvailableTrue(PageRequest.of(0, 2));
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(4);
    }

    @Test
    void delete_removesDocument() {
        productRepository.deleteById("1");
        try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        assertThat(productRepository.findById("1")).isEmpty();
    }

    @Test
    void count_returnsCorrectNumber() {
        assertThat(productRepository.count()).isEqualTo(5);
    }

    // ── Helper ────────────────────────────────────────────────────────────

    private Product product(String id, String name, String desc, String category,
                             double price, int stock, List<String> tags,
                             boolean available, double rating) {
        return new Product(id, name, desc, category, price, stock, tags,
                available, LocalDate.now(), rating);
    }
}
