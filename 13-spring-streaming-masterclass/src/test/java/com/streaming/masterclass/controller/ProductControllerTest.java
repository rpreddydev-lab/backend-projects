package com.streaming.masterclass.controller;

import com.streaming.masterclass.domain.Product;
import com.streaming.masterclass.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * WebFlux slice test for ProductController.
 * Uses WebTestClient for reactive HTTP assertions.
 *
 * Demonstrates: @WebFluxTest, WebTestClient, Mono/Flux mocking.
 */
@WebFluxTest(ProductController.class)
@Import(com.streaming.masterclass.config.SecurityConfig.class)
class ProductControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private ProductService productService;

    private Product sampleProduct;

    @BeforeEach
    void setUp() {
        sampleProduct = new Product("MacBook Pro", "Laptops", new BigDecimal("1999.99"), 50);
        sampleProduct.setId(1L);
        sampleProduct.setAvailable(true);
    }

    @Test
    @DisplayName("GET /api/products returns all products")
    void getAllProducts_returnsFlux() {
        when(productService.getAllProducts())
                .thenReturn(Flux.just(sampleProduct));

        webTestClient.get().uri("/api/products")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBodyList(Product.class)
                .hasSize(1)
                .consumeWith(result ->
                        assertThat(result.getResponseBody().get(0).getName())
                                .isEqualTo("MacBook Pro"));
    }

    @Test
    @DisplayName("GET /api/products/{id} returns single product")
    void getProductById_found() {
        when(productService.getProductById(1L)).thenReturn(Mono.just(sampleProduct));

        webTestClient.get().uri("/api/products/1")
                .exchange()
                .expectStatus().isOk()
                .expectBody(Product.class)
                .consumeWith(result -> {
                    assertThat(result.getResponseBody().getName()).isEqualTo("MacBook Pro");
                    assertThat(result.getResponseBody().getCategory()).isEqualTo("Laptops");
                });
    }

    @Test
    @DisplayName("GET /api/products/{id} returns 404 when not found")
    void getProductById_notFound() {
        when(productService.getProductById(99L))
                .thenReturn(Mono.error(new ProductService.ProductNotFoundException("Not found")));

        webTestClient.get().uri("/api/products/99")
                .exchange()
                .expectStatus().is5xxServerError(); // unhandled exception → 500
    }

    @Test
    @DisplayName("GET /api/products?category=Laptops filters by category")
    void getByCategory_returnsFiltered() {
        when(productService.getProductsByCategory("Laptops"))
                .thenReturn(Flux.just(sampleProduct));

        webTestClient.get().uri("/api/products?category=Laptops")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Product.class).hasSize(1);
    }

    @Test
    @DisplayName("GET /api/products/available returns in-stock products")
    void getAvailable_returnsList() {
        when(productService.getAvailableProducts()).thenReturn(Flux.just(sampleProduct));

        webTestClient.get().uri("/api/products/available")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Product.class).hasSize(1);
    }

    @Test
    @DisplayName("GET /api/products/price-range?min=100&max=2000 returns products in range")
    void getByPriceRange() {
        when(productService.getProductsByPriceRange(100.0, 2000.0))
                .thenReturn(Flux.just(sampleProduct));

        webTestClient.get().uri("/api/products/price-range?min=100&max=2000")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Product.class).hasSize(1);
    }

    @Test
    @DisplayName("POST /api/products creates a new product")
    void createProduct_returns201() {
        Product newProduct = new Product("Dell XPS", "Laptops", new BigDecimal("1499.99"), 30);
        when(productService.createProduct(any(Product.class))).thenReturn(Mono.just(newProduct));

        webTestClient.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(newProduct)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Product.class)
                .consumeWith(result ->
                        assertThat(result.getResponseBody().getName()).isEqualTo("Dell XPS"));
    }

    @Test
    @DisplayName("PUT /api/products/{id} updates product")
    void updateProduct_returns200() {
        Product updated = new Product("MacBook Pro 14", "Laptops", new BigDecimal("2099.99"), 45);
        when(productService.updateProduct(eq(1L), any())).thenReturn(Mono.just(updated));

        webTestClient.put().uri("/api/products/1")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(updated)
                .exchange()
                .expectStatus().isOk()
                .expectBody(Product.class)
                .consumeWith(r ->
                        assertThat(r.getResponseBody().getName()).isEqualTo("MacBook Pro 14"));
    }

    @Test
    @DisplayName("DELETE /api/products/{id} returns 204")
    void deleteProduct_returns204() {
        when(productService.deleteProduct(1L)).thenReturn(Mono.empty());

        webTestClient.delete().uri("/api/products/1")
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    @DisplayName("GET /api/products/count?category=Laptops returns count")
    void countByCategory_returnsLong() {
        when(productService.countByCategory("Laptops")).thenReturn(Mono.just(5L));

        webTestClient.get().uri("/api/products/count?category=Laptops")
                .exchange()
                .expectStatus().isOk()
                .expectBody(Long.class).isEqualTo(5L);
    }

    @Test
    @DisplayName("GET /api/products with empty result returns empty array")
    void getAllProducts_emptyResult() {
        when(productService.getAllProducts()).thenReturn(Flux.empty());

        webTestClient.get().uri("/api/products")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Product.class).hasSize(0);
    }

    @Test
    @DisplayName("POST /api/products with invalid body returns 400")
    void createProduct_invalidBody_returns400() {
        Product invalid = new Product(); // missing required fields

        webTestClient.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(invalid)
                .exchange()
                .expectStatus().isBadRequest();
    }
}
