package com.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.*;

/**
 * FallbackTest — verifies circuit breaker fallback responses are returned
 * when the gateway cannot reach a service.
 *
 * The fallback endpoints are served directly by FallbackController.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.autoconfigure.exclude=" +
                "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.redis.RedisReactiveAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
        "gateway.jwt.secret=test-secret-key-that-is-at-least-32-characters-long!"
})
class FallbackTest {

    @Autowired
    WebTestClient webTestClient;

    @BeforeAll
    static void setup() {
        // No WireMock needed — fallback endpoints are handled internally
        System.setProperty("test.wiremock.port", "19999");
    }

    @AfterAll
    static void teardown() {
        System.clearProperty("test.wiremock.port");
    }

    @Test
    void userServiceFallback_returns503() {
        webTestClient.get()
                .uri("/fallback/user-service")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.status").isEqualTo("error")
                .jsonPath("$.service").isEqualTo("user-service")
                .jsonPath("$.message").isNotEmpty()
                .jsonPath("$.retryAfter").isEqualTo("30s");
    }

    @Test
    void orderServiceFallback_returns503() {
        webTestClient.get()
                .uri("/fallback/order-service")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("order-service");
    }

    @Test
    void productServiceFallback_returns503() {
        webTestClient.get()
                .uri("/fallback/product-service")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("product-service");
    }

    @Test
    void defaultFallback_returns503() {
        webTestClient.get()
                .uri("/fallback/default")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.timestamp").isNotEmpty();
    }
}
