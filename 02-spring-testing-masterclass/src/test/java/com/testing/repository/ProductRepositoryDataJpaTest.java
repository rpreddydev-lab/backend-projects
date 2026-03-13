package com.testing.repository;

import com.testing.entity.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;

/**
 * @DataJpaTest slice — loads ONLY JPA layer: entities, repositories, H2 in-memory DB.
 * No web layer, no services. Fast and isolated.
 *
 * Demonstrates:
 * - Custom query methods (findByName, findByPriceLessThanEqual)
 * - existsByName
 * - Transaction rollback between tests (each test gets fresh DB)
 */
@DataJpaTest
@DisplayName("ProductRepository — @DataJpaTest")
class ProductRepositoryDataJpaTest {

    @Autowired
    ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        productRepository.save(new Product("Laptop Pro", new BigDecimal("1299.99"), 10));
        productRepository.save(new Product("Wireless Mouse", new BigDecimal("49.99"), 100));
        productRepository.save(new Product("USB Hub",  new BigDecimal("29.99"),  0));
        productRepository.save(new Product("Monitor 4K", new BigDecimal("699.99"), 5));
    }

    @Nested
    @DisplayName("findByName")
    class FindByName {

        @Test
        @DisplayName("returns product when name matches exactly")
        void findByName_exactMatch_returnsProduct() {
            var result = productRepository.findByName("Laptop Pro");
            assertThat(result).isPresent()
                    .hasValueSatisfying(p -> {
                        assertThat(p.getName()).isEqualTo("Laptop Pro");
                        assertThat(p.getPrice()).isEqualByComparingTo("1299.99");
                    });
        }

        @Test
        @DisplayName("returns empty when name not found")
        void findByName_noMatch_returnsEmpty() {
            assertThat(productRepository.findByName("Nonexistent")).isEmpty();
        }
    }

    @Nested
    @DisplayName("findByPriceLessThanEqual")
    class FindByMaxPrice {

        @Test
        @DisplayName("returns only products within price ceiling")
        void findByMaxPrice_returnsProductsUnderThreshold() {
            var results = productRepository.findByPriceLessThanEqual(new BigDecimal("50.00"));

            assertThat(results).hasSize(2)
                    .extracting(Product::getName)
                    .containsExactlyInAnyOrder("Wireless Mouse", "USB Hub");
        }

        @Test
        @DisplayName("returns all products when price ceiling is very high")
        void findByMaxPrice_veryHighCeiling_returnsAll() {
            var results = productRepository.findByPriceLessThanEqual(new BigDecimal("9999.99"));
            assertThat(results).hasSize(4);
        }

        @Test
        @DisplayName("returns empty list when price ceiling is below all products")
        void findByMaxPrice_belowAllPrices_returnsEmpty() {
            var results = productRepository.findByPriceLessThanEqual(new BigDecimal("1.00"));
            assertThat(results).isEmpty();
        }
    }

    @Nested
    @DisplayName("findByStockQuantityGreaterThan")
    class FindInStock {

        @Test
        @DisplayName("excludes out-of-stock products")
        void findInStock_excludesZeroStockProducts() {
            var results = productRepository.findByStockQuantityGreaterThan(0);

            assertThat(results).hasSize(3)
                    .extracting(Product::getName)
                    .doesNotContain("USB Hub"); // stock = 0
        }
    }

    @Nested
    @DisplayName("existsByName")
    class ExistsByName {

        @Test
        @DisplayName("returns true for existing product name")
        void existsByName_whenExists_returnsTrue() {
            assertThat(productRepository.existsByName("Laptop Pro")).isTrue();
        }

        @Test
        @DisplayName("returns false for unknown product name")
        void existsByName_whenNotExists_returnsFalse() {
            assertThat(productRepository.existsByName("Unknown Product")).isFalse();
        }
    }
}
