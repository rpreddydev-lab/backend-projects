package com.caching.service;

import com.caching.exception.ResourceNotFoundException;
import com.caching.model.Product;
import com.caching.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Random;

/**
 * PriceService — demonstrates short-TTL caching for volatile data.
 *
 * The "prices" cache has a 1-minute TTL (configured in CacheConfig).
 * This simulates a service that fetches live prices from an external system,
 * with a short cache to avoid hammering the external API.
 *
 * Pattern demonstrated: Cache-aside for volatile / time-sensitive data.
 */
@Service
public class PriceService {

    private static final Logger log = LoggerFactory.getLogger(PriceService.class);
    private static final Random RANDOM = new Random();

    private final ProductRepository productRepository;

    public PriceService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Get live price for a product.
     * Cached in "prices" cache (1 minute TTL).
     * Simulates a slight price fluctuation (±5%) from the base price.
     *
     * unless = "false" — always cache regardless of value.
     */
    @Cacheable(cacheNames = "prices", key = "#productId")
    public BigDecimal getLivePrice(Long productId) {
        log.info("[EXTERNAL API HIT] Fetching live price for product {}", productId);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        // Simulate live price: base price ± up to 5%
        double fluctuation = 1.0 + (RANDOM.nextDouble() * 0.10 - 0.05); // -5% to +5%
        BigDecimal livePrice = product.getPrice()
                .multiply(BigDecimal.valueOf(fluctuation))
                .setScale(2, RoundingMode.HALF_UP);

        log.info("Live price for product {}: {} (base: {})", productId, livePrice, product.getPrice());
        return livePrice;
    }

    /**
     * Get live price with a discount for premium customers.
     * Key includes both productId and customerId for customer-specific caching.
     */
    @Cacheable(cacheNames = "prices", key = "#productId + '-' + #customerId")
    public BigDecimal getDiscountedPrice(Long productId, String customerId) {
        log.info("[EXTERNAL API HIT] Fetching discounted price for product {} / customer {}",
                productId, customerId);
        BigDecimal basePrice = getLivePrice(productId);
        // 10% discount for premium customers
        BigDecimal discount = basePrice.multiply(BigDecimal.valueOf(0.10)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal discountedPrice = basePrice.subtract(discount);
        log.info("Discounted price: {} (10% off {})", discountedPrice, basePrice);
        return discountedPrice;
    }

    /**
     * Manually invalidate cached price for a product (e.g. after price update).
     */
    @CacheEvict(cacheNames = "prices", key = "#productId")
    public void evictPrice(Long productId) {
        log.info("Evicted price cache for product {}", productId);
    }

    /**
     * Clear all prices — e.g. at end of trading day.
     */
    @CacheEvict(cacheNames = "prices", allEntries = true)
    public void evictAllPrices() {
        log.info("Evicted ALL prices from cache");
    }
}
