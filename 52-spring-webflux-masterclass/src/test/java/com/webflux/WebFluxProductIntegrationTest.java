package com.webflux;

import com.webflux.domain.ProductRepository;
import com.webflux.dto.ProductRequest;
import com.webflux.dto.ProductResponse;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * WebFlux integration tests using {@link WebTestClient}.
 *
 * <p>Key WebFlux testing concepts demonstrated:</p>
 * <ul>
 *   <li>{@link WebTestClient} — reactive equivalent of MockMvc</li>
 *   <li>{@code expectBodyList} — assert on Flux (multiple items)</li>
 *   <li>{@code expectBody} — assert on Mono (single item)</li>
 *   <li>{@code returnResult} — access raw response for further assertions</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@ActiveProfiles("test")
@DisplayName("WebFlux Product API Integration Tests")
class WebFluxProductIntegrationTest {

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void clearData() {
        productRepository.deleteAll().block();
    }

    // ── CREATE ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/products — creates product and returns 201")
    void createProduct_validRequest_returns201() {
        ProductRequest req = ProductRequest.builder()
                .name("iPhone 16 Pro")
                .description("A18 chip, titanium")
                .price(new BigDecimal("1099.99"))
                .stock(15)
                .build();

        webTestClient.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(req)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(ProductResponse.class)
                .value(res -> {
                    assertThat(res.getId()).isNotNull();
                    assertThat(res.getName()).isEqualTo("iPhone 16 Pro");
                    assertThat(res.getPrice()).isEqualByComparingTo("1099.99");
                });
    }

    @Test
    @DisplayName("POST /api/products — null price returns 400 Bad Request (Bean Validation)")
    void createProduct_nullPrice_returnsError() {
        ProductRequest req = ProductRequest.builder()
                .name("Item")
                .price(null)
                .stock(1)
                .build();

        webTestClient.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(req)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Validation Error")
                .jsonPath("$.errors.price").isEqualTo("Price is required");
    }

    // ── READ ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/products — returns Flux of all products")
    void getAllProducts_returnsAll() {
        createProduct("Keyboard", "99.99", 10);
        createProduct("Mouse", "49.99", 20);

        webTestClient.get().uri("/api/products")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(ProductResponse.class)
                .hasSize(2);
    }

    @Test
    @DisplayName("GET /api/products — empty list when no products")
    void getAllProducts_emptyRepository_returnsEmptyList() {
        webTestClient.get().uri("/api/products")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(ProductResponse.class)
                .hasSize(0);
    }

    @Test
    @DisplayName("GET /api/products/{id} — returns Mono of product")
    void getProductById_existingId_returnsProduct() {
        ProductResponse created = createProduct("Monitor 4K", "499.99", 3);

        webTestClient.get().uri("/api/products/{id}", created.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody(ProductResponse.class)
                .value(res -> assertThat(res.getName()).isEqualTo("Monitor 4K"));
    }

    @Test
    @DisplayName("GET /api/products/{id} — non-existent id returns 404")
    void getProductById_nonExistentId_returns404() {
        webTestClient.get().uri("/api/products/{id}", 9999L)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Product Not Found");
    }

    @Test
    @DisplayName("GET /api/products/by-price — filters by max price")
    void getByMaxPrice_returnsFilteredProducts() {
        createProduct("Cheap", "50.00", 5);
        createProduct("Mid", "150.00", 5);
        createProduct("Premium", "500.00", 5);

        webTestClient.get().uri("/api/products/by-price?maxPrice=150.00")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(ProductResponse.class)
                .hasSize(2);
    }

    @Test
    @DisplayName("GET /api/products/in-stock — returns only products with stock > 0")
    void getInStock_returnsOnlyInStockProducts() {
        createProduct("Available", "100.00", 5);
        createProductWithStock("Sold Out", "200.00", 0);

        webTestClient.get().uri("/api/products/in-stock")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(ProductResponse.class)
                .hasSize(1)
                .value(list -> assertThat(list.get(0).getName()).isEqualTo("Available"));
    }

    // ── UPDATE ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /api/products/{id} — updates product successfully")
    void updateProduct_existingId_returnsUpdated() {
        ProductResponse created = createProduct("Old Name", "100.00", 5);

        ProductRequest update = ProductRequest.builder()
                .name("New Name")
                .price(new BigDecimal("120.00"))
                .stock(10)
                .build();

        webTestClient.put().uri("/api/products/{id}", created.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(update)
                .exchange()
                .expectStatus().isOk()
                .expectBody(ProductResponse.class)
                .value(res -> {
                    assertThat(res.getName()).isEqualTo("New Name");
                    assertThat(res.getPrice()).isEqualByComparingTo("120.00");
                });
    }

    @Test
    @DisplayName("PUT /api/products/{id} — non-existent id returns 404")
    void updateProduct_nonExistentId_returns404() {
        ProductRequest update = ProductRequest.builder()
                .name("X").price(new BigDecimal("10.00")).stock(1).build();

        webTestClient.put().uri("/api/products/{id}", 9999L)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(update)
                .exchange()
                .expectStatus().isNotFound();
    }

    // ── DELETE ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/products/{id} — deletes and returns 204")
    void deleteProduct_existingId_returns204() {
        ProductResponse created = createProduct("To Delete", "50.00", 1);

        webTestClient.delete().uri("/api/products/{id}", created.getId())
                .exchange()
                .expectStatus().isNoContent();

        webTestClient.get().uri("/api/products/{id}", created.getId())
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    @DisplayName("DELETE /api/products/{id} — non-existent id returns 404")
    void deleteProduct_nonExistentId_returns404() {
        webTestClient.delete().uri("/api/products/{id}", 9999L)
                .exchange()
                .expectStatus().isNotFound();
    }

    // ── Actuator ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /actuator/health — returns UP")
    void actuatorHealth_returnsUp() {
        webTestClient.get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private ProductResponse createProduct(String name, String price, int stock) {
        return webTestClient.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(ProductRequest.builder()
                        .name(name)
                        .price(new BigDecimal(price))
                        .stock(stock)
                        .build())
                .exchange()
                .expectBody(ProductResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private ProductResponse createProductWithStock(String name, String price, int stock) {
        return createProduct(name, price, stock);
    }
}
