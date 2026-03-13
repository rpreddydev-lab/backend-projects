package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.Product;
import com.streaming.masterclass.repository.ProductRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ProductService.
 * Uses Mockito to mock ProductRepository.
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    private Product sampleProduct() {
        Product p = new Product();
        p.setId(1L);
        p.setName("Test Laptop");
        p.setCategory("Electronics");
        p.setPrice(new BigDecimal("999.99"));
        p.setStockQuantity(10);
        p.setAvailable(true);
        return p;
    }

    // -------------------------------------------------------------------------
    // getAllProducts
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAllProducts returns all products from repository")
    void getAllProducts_returnsAll() {
        Product p1 = sampleProduct();
        Product p2 = sampleProduct(); p2.setId(2L); p2.setName("Mouse");
        when(productRepository.findAll()).thenReturn(Flux.just(p1, p2));

        StepVerifier.create(productService.getAllProducts())
                .expectNext(p1, p2)
                .expectComplete()
                .verify();
    }

    @Test
    @DisplayName("getAllProducts returns empty flux when no products")
    void getAllProducts_empty() {
        when(productRepository.findAll()).thenReturn(Flux.empty());

        StepVerifier.create(productService.getAllProducts())
                .expectComplete()
                .verify();
    }

    // -------------------------------------------------------------------------
    // getProductById
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getProductById returns product when found")
    void getProductById_found() {
        Product product = sampleProduct();
        when(productRepository.findById(1L)).thenReturn(Mono.just(product));

        StepVerifier.create(productService.getProductById(1L))
                .expectNext(product)
                .expectComplete()
                .verify();
    }

    @Test
    @DisplayName("getProductById throws exception when not found")
    void getProductById_notFound_throwsException() {
        when(productRepository.findById(99L)).thenReturn(Mono.empty());

        StepVerifier.create(productService.getProductById(99L))
                .expectError(ProductService.ProductNotFoundException.class)
                .verify();
    }

    // -------------------------------------------------------------------------
    // getAvailableProducts
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAvailableProducts delegates to repository findAllInStock")
    void getAvailableProducts_delegatesToRepo() {
        Product available = sampleProduct();
        when(productRepository.findAllInStock()).thenReturn(Flux.just(available));

        StepVerifier.create(productService.getAvailableProducts())
                .expectNext(available)
                .expectComplete()
                .verify();
    }

    // -------------------------------------------------------------------------
    // getProductsByCategory
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getProductsByCategory filters by category")
    void getProductsByCategory_filtersCorrectly() {
        Product p = sampleProduct();
        when(productRepository.findByCategory("Electronics")).thenReturn(Flux.just(p));

        StepVerifier.create(productService.getProductsByCategory("Electronics"))
                .expectNext(p)
                .expectComplete()
                .verify();
    }

    // -------------------------------------------------------------------------
    // createProduct
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("createProduct saves and returns the new product")
    void createProduct_savesAndReturns() {
        Product toSave = sampleProduct();
        toSave.setId(null);
        Product saved = sampleProduct();
        when(productRepository.save(any(Product.class))).thenReturn(Mono.just(saved));

        StepVerifier.create(productService.createProduct(toSave))
                .expectNext(saved)
                .expectComplete()
                .verify();

        verify(productRepository).save(toSave);
    }

    // -------------------------------------------------------------------------
    // updateProduct
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("updateProduct — updates fields and saves")
    void updateProduct_updatesFields() {
        Product existing = sampleProduct();
        Product update = new Product();
        update.setName("Updated Laptop");
        update.setCategory("Computers");
        update.setPrice(new BigDecimal("1199.99"));
        update.setStockQuantity(5);
        update.setDescription("New desc");
        update.setAvailable(true);

        Product saved = sampleProduct();
        saved.setName("Updated Laptop");

        when(productRepository.findById(1L)).thenReturn(Mono.just(existing));
        when(productRepository.save(any(Product.class))).thenReturn(Mono.just(saved));

        StepVerifier.create(productService.updateProduct(1L, update))
                .expectNext(saved)
                .expectComplete()
                .verify();

        verify(productRepository).save(any(Product.class));
    }

    @Test
    @DisplayName("updateProduct throws exception when product not found")
    void updateProduct_notFound_throwsException() {
        when(productRepository.findById(99L)).thenReturn(Mono.empty());

        StepVerifier.create(productService.updateProduct(99L, sampleProduct()))
                .expectError(ProductService.ProductNotFoundException.class)
                .verify();
    }

    // -------------------------------------------------------------------------
    // deleteProduct
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("deleteProduct finds then deletes the product")
    void deleteProduct_callsDelete() {
        Product product = sampleProduct();
        when(productRepository.findById(1L)).thenReturn(Mono.just(product));
        when(productRepository.delete(product)).thenReturn(Mono.empty());

        StepVerifier.create(productService.deleteProduct(1L))
                .expectComplete()
                .verify();

        verify(productRepository).delete(product);
    }

    // -------------------------------------------------------------------------
    // countByCategory
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("countByCategory returns count from repository")
    void countByCategory_returnsCount() {
        when(productRepository.countByCategory("Electronics")).thenReturn(Mono.just(5L));

        StepVerifier.create(productService.countByCategory("Electronics"))
                .expectNext(5L)
                .expectComplete()
                .verify();
    }

    // -------------------------------------------------------------------------
    // streamAllProducts
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("streamAllProducts adds delay between items")
    void streamAllProducts_withDelay_emitsAll() {
        Product p1 = sampleProduct();
        Product p2 = sampleProduct(); p2.setId(2L);
        when(productRepository.findAll()).thenReturn(Flux.just(p1, p2));

        List<Product> results = productService.streamAllProducts(Duration.ofMillis(10))
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(results).hasSize(2);
    }

    @Test
    @DisplayName("getProductsByPriceRange delegates to repository")
    void getProductsByPriceRange_delegates() {
        Product p = sampleProduct();
        when(productRepository.findByPriceBetween(500.0, 1500.0)).thenReturn(Flux.just(p));

        StepVerifier.create(productService.getProductsByPriceRange(500.0, 1500.0))
                .expectNext(p)
                .expectComplete()
                .verify();
    }
}
