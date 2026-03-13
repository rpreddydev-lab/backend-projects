package com.testing.service;

import com.testing.dto.ProductRequest;
import com.testing.entity.Product;
import com.testing.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.*;

/**
 * Pure unit tests for ProductService — no Spring context, no DB.
 * Demonstrates: Mockito BDD style, @Nested for grouping, parameterized tests,
 * exception assertions, and verify() interactions.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProductService")
class ProductServiceTest {

    @Mock
    ProductRepository productRepository;

    @InjectMocks
    ProductService productService;

    private Product laptopProduct;

    @BeforeEach
    void setUp() {
        laptopProduct = new Product("Laptop Pro", new BigDecimal("1299.99"), 10);
        setId(laptopProduct, 1L);
    }

    // ─── findById ────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("findById")
    class FindById {

        @Test
        @DisplayName("returns product when found")
        void findById_whenProductExists_returnsProductResponse() {
            given(productRepository.findById(1L)).willReturn(Optional.of(laptopProduct));

            var result = productService.findById(1L);

            assertThat(result.id()).isEqualTo(1L);
            assertThat(result.name()).isEqualTo("Laptop Pro");
            assertThat(result.price()).isEqualByComparingTo("1299.99");
            assertThat(result.stockQuantity()).isEqualTo(10);
        }

        @Test
        @DisplayName("throws NoSuchElementException when not found")
        void findById_whenProductNotFound_throwsNoSuchElementException() {
            given(productRepository.findById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> productService.findById(99L))
                    .isInstanceOf(NoSuchElementException.class)
                    .hasMessageContaining("99");
        }
    }

    // ─── findAll ─────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("findAll")
    class FindAll {

        @Test
        @DisplayName("returns all products from repository")
        void findAll_returnsAllProducts() {
            var mouse = new Product("Mouse", new BigDecimal("29.99"), 50);
            given(productRepository.findAll()).willReturn(List.of(laptopProduct, mouse));

            var result = productService.findAll();

            assertThat(result).hasSize(2)
                    .extracting("name").containsExactly("Laptop Pro", "Mouse");
        }

        @Test
        @DisplayName("returns empty list when no products")
        void findAll_whenEmpty_returnsEmptyList() {
            given(productRepository.findAll()).willReturn(List.of());

            assertThat(productService.findAll()).isEmpty();
        }
    }

    // ─── create ──────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("create")
    class Create {

        @Test
        @DisplayName("creates and returns new product")
        void create_withValidRequest_savesAndReturnsProduct() {
            var request = new ProductRequest("Monitor", new BigDecimal("399.99"), 20);
            var saved = new Product("Monitor", new BigDecimal("399.99"), 20);
            setId(saved, 2L);

            given(productRepository.existsByName("Monitor")).willReturn(false);
            given(productRepository.save(any(Product.class))).willReturn(saved);

            var result = productService.create(request);

            assertThat(result.name()).isEqualTo("Monitor");
            assertThat(result.price()).isEqualByComparingTo("399.99");
            then(productRepository).should().save(any(Product.class));
        }

        @Test
        @DisplayName("throws when product name already exists")
        void create_whenNameAlreadyExists_throwsIllegalArgumentException() {
            given(productRepository.existsByName("Laptop Pro")).willReturn(true);
            var request = new ProductRequest("Laptop Pro", new BigDecimal("999.00"), 5);

            assertThatThrownBy(() -> productService.create(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Laptop Pro");

            then(productRepository).should(never()).save(any());
        }
    }

    // ─── delete ──────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("delete")
    class Delete {

        @Test
        @DisplayName("deletes existing product")
        void delete_whenProductExists_deletesSuccessfully() {
            given(productRepository.existsById(1L)).willReturn(true);
            willDoNothing().given(productRepository).deleteById(1L);

            assertThatCode(() -> productService.delete(1L)).doesNotThrowAnyException();
            then(productRepository).should().deleteById(1L);
        }

        @Test
        @DisplayName("throws NoSuchElementException for non-existent id")
        void delete_whenProductNotFound_throwsNoSuchElementException() {
            given(productRepository.existsById(99L)).willReturn(false);

            assertThatThrownBy(() -> productService.delete(99L))
                    .isInstanceOf(NoSuchElementException.class);

            then(productRepository).should(never()).deleteById(any());
        }
    }

    // ─── findByMaxPrice ───────────────────────────────────────────────────────

    @ParameterizedTest(name = "maxPrice={0} — repository is queried")
    @ValueSource(strings = {"10.00", "500.00", "9999.99"})
    @DisplayName("findByMaxPrice delegates to repository with correct price")
    void findByMaxPrice_alwaysDelegatesToRepository(String maxPrice) {
        var price = new BigDecimal(maxPrice);
        given(productRepository.findByPriceLessThanEqual(price)).willReturn(List.of());

        productService.findByMaxPrice(price);

        then(productRepository).should().findByPriceLessThanEqual(price);
    }

    // ─── helper ──────────────────────────────────────────────────────────────

    /** Reflectively set the ID on entities (no public setter for ID) */
    private static void setId(Product product, Long id) {
        try {
            var field = Product.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(product, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
