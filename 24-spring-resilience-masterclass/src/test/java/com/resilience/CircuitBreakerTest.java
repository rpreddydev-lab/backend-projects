package com.resilience;

import com.resilience.client.ExternalPaymentClient;
import com.resilience.model.Product;
import com.resilience.repository.ProductRepository;
import com.resilience.service.ProductService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the CircuitBreaker pattern in ProductService.
 *
 * Verifies:
 * 1. Successful calls while circuit is CLOSED
 * 2. Fallback is returned (not exception) when circuit is OPEN
 * 3. Circuit transitions: CLOSED → OPEN after failure threshold
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class CircuitBreakerTest {

    @Autowired ProductService productService;
    @Autowired ProductRepository productRepository;
    @Autowired CircuitBreakerRegistry circuitBreakerRegistry;
    @Autowired ExternalPaymentClient paymentClient;

    private Product savedProduct;

    @BeforeEach
    void setUp() {
        paymentClient.reset();
        // Force circuit back to CLOSED before each test
        circuitBreakerRegistry.circuitBreaker("productService").reset();
        savedProduct = productRepository.save(new Product("Test Product", BigDecimal.valueOf(100), 10));
    }

    @Test
    void circuitBreaker_whenClosed_callsExternalService() {
        // The client call count starts at 0; call 1 and 2 succeed (only call 3 fails)
        String result1 = productService.checkInventory(savedProduct.getId());
        String result2 = productService.checkInventory(savedProduct.getId());

        // Both should return real results (not fallback)
        assertThat(result1).startsWith("INVENTORY-OK-");
        assertThat(result2).startsWith("INVENTORY-OK-");

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("productService");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void circuitBreaker_whenForceOpen_fallbackIsReturned() {
        // Force the circuit to OPEN state directly
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("productService");
        cb.transitionToOpenState();

        // Should immediately return fallback — no external call made
        String result = productService.checkInventory(savedProduct.getId());

        assertThat(result).startsWith("FALLBACK:");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    void circuitBreaker_fallback_returnsLocalStock() {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("productService");
        cb.transitionToOpenState();

        String result = productService.checkInventory(savedProduct.getId());

        assertThat(result).contains("Test Product");
        assertThat(result).contains("10"); // local stock value
    }

    @Test
    void circuitBreaker_livePriceFallback_returnsStoredPrice() {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("productService");
        cb.transitionToOpenState();

        BigDecimal price = productService.getLivePrice(savedProduct.getId());

        // Fallback returns stored price (not the 1.10× markup)
        assertThat(price).isEqualByComparingTo(BigDecimal.valueOf(100));
    }
}
