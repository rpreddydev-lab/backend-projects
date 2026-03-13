package com.resilience.service;

import com.resilience.client.ExternalPaymentClient;
import com.resilience.exception.ResourceNotFoundException;
import com.resilience.model.Product;
import com.resilience.repository.ProductRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Demonstrates the CircuitBreaker pattern.
 *
 * The @CircuitBreaker annotation wraps calls to ExternalPaymentClient.
 * When failures exceed the configured threshold, the circuit OPENS and
 * all subsequent calls immediately invoke the fallback without hitting
 * the failing service — giving it time to recover.
 *
 * States:
 *  CLOSED   → normal operation, calls pass through
 *  OPEN     → circuit tripped, fallback invoked immediately
 *  HALF_OPEN → probe calls allowed; success → CLOSED, failure → OPEN again
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final String CB_NAME = "productService";

    private final ProductRepository productRepository;
    private final ExternalPaymentClient paymentClient;

    public ProductService(ProductRepository productRepository,
                          ExternalPaymentClient paymentClient) {
        this.productRepository = productRepository;
        this.paymentClient = paymentClient;
    }

    // ─── CRUD ────────────────────────────────────────────────────────────────

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public Product findById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    public Product save(Product product) {
        return productRepository.save(product);
    }

    // ─── CircuitBreaker demo ──────────────────────────────────────────────────

    /**
     * Calls the external inventory check wrapped in a CircuitBreaker.
     * When the circuit is OPEN, the fallback returns a cached/default response.
     */
    @CircuitBreaker(name = CB_NAME, fallbackMethod = "inventoryFallback")
    public String checkInventory(Long productId) {
        Product product = findById(productId);
        log.info("Checking inventory for product '{}' via external service", product.getName());
        return paymentClient.checkInventory(String.valueOf(productId));
    }

    /**
     * Fallback: circuit is OPEN or call failed.
     * Returns the last known stock from our own DB.
     */
    public String inventoryFallback(Long productId, Throwable ex) {
        log.warn("CircuitBreaker OPEN for productService — using fallback. Cause: {}", ex.getMessage());
        return productRepository.findById(productId)
                .map(p -> "FALLBACK: local stock for '" + p.getName() + "' = " + p.getStock())
                .orElse("FALLBACK: product " + productId + " not found locally");
    }

    /**
     * Combines CircuitBreaker with a more complex call — enriches product with live price.
     */
    @CircuitBreaker(name = CB_NAME, fallbackMethod = "livePriceFallback")
    public BigDecimal getLivePrice(Long productId) {
        Product product = findById(productId);
        // Simulate external pricing call that may fail
        String result = paymentClient.checkInventory("price-" + productId);
        log.info("Live price response: {}", result);
        // Return stored price + 10% markup from external service
        return product.getPrice().multiply(BigDecimal.valueOf(1.10));
    }

    public BigDecimal livePriceFallback(Long productId, Throwable ex) {
        log.warn("Live price fallback for product {} — returning stored price. Cause: {}", productId, ex.getMessage());
        return findById(productId).getPrice();
    }
}
