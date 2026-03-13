package com.redis.masterclass.service;

import com.redis.masterclass.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

/**
 * ReactiveRedisService — Concept: Reactive Redis (ReactiveRedisTemplate)
 *
 * Spring Data Redis provides a fully non-blocking, reactive API via
 * ReactiveRedisTemplate<K, V> backed by Lettuce's NIO reactor.
 *
 * Key benefits:
 *   - Non-blocking I/O — no thread-per-connection overhead
 *   - Back-pressure — consumer controls data flow
 *   - Composable pipelines — chain operators without callbacks
 *   - Compatible with Project Reactor / WebFlux
 *
 * Reactive vs Imperative:
 *   Imperative:  String v = redisTemplate.opsForValue().get(k);  // blocks
 *   Reactive:    Mono<String> v = reactiveTemplate.opsForValue().get(k);  // non-blocking
 *
 * When to use reactive:
 *   - WebFlux endpoints that should be fully async
 *   - Batch reads where you want to fire N requests concurrently (Flux.merge)
 *   - Streaming pub/sub (subscribe() returns Flux<Message>)
 *
 * Note: ReactiveRedisTemplate uses the same serializers as the primary template
 * (GenericJackson2JsonRedisSerializer for values, StringRedisSerializer for keys).
 */
@Service
public class ReactiveRedisService {

    private static final Logger log = LoggerFactory.getLogger(ReactiveRedisService.class);

    private final ReactiveRedisTemplate<String, Object> reactiveRedisTemplate;

    @Value("${app.redis.keys.product-prefix:masterclass:product:}")
    private String productPrefix;

    public ReactiveRedisService(ReactiveRedisTemplate<String, Object> reactiveRedisTemplate) {
        this.reactiveRedisTemplate = reactiveRedisTemplate;
    }

    /**
     * Reactively get a product by key.
     * Returns Mono.empty() if key not found.
     */
    public Mono<Product> getProduct(String productId) {
        String key = productPrefix + productId;
        return reactiveRedisTemplate.opsForValue()
                .get(key)
                .cast(Product.class)
                .doOnNext(p -> log.debug("[REACTIVE] GET {} → {}", key, p.getId()))
                .doOnError(e -> log.error("[REACTIVE] Error getting {}: {}", key, e.getMessage()));
    }

    /**
     * Reactively save a product with TTL.
     * Returns Mono<Boolean> — true on success.
     */
    public Mono<Boolean> saveProduct(Product product) {
        String key = productPrefix + product.getId();
        return reactiveRedisTemplate.opsForValue()
                .set(key, product, Duration.ofMinutes(10))
                .doOnNext(ok -> log.debug("[REACTIVE] SET {} → {}", key, ok))
                .doOnError(e -> log.error("[REACTIVE] Error saving {}: {}", key, e.getMessage()));
    }

    /**
     * Fetch multiple products concurrently — demonstrates Flux.merge.
     * All N GET commands are sent concurrently (in parallel), results are
     * collected as they arrive. Total latency ≈ max(individual latencies).
     */
    public Flux<Product> getProductsConcurrently(List<String> productIds) {
        return Flux.fromIterable(productIds)
                .flatMap(id ->
                        reactiveRedisTemplate.opsForValue()
                                .get(productPrefix + id)
                                .cast(Product.class)
                                .onErrorResume(e -> {
                                    log.warn("[REACTIVE] Skipping {}: {}", id, e.getMessage());
                                    return Mono.empty();
                                })
                )
                .doOnComplete(() -> log.debug("[REACTIVE] Concurrent fetch complete for {} ids",
                        productIds.size()));
    }

    /**
     * Delete a product reactively.
     * Returns Mono<Boolean> — true if key existed and was deleted.
     */
    public Mono<Boolean> deleteProduct(String productId) {
        return reactiveRedisTemplate.delete(productPrefix + productId)
                .map(count -> count > 0)
                .doOnNext(deleted -> log.debug("[REACTIVE] DEL {} → {}", productId, deleted));
    }

    /**
     * Check if a product key exists (reactive).
     * Returns Mono<Boolean>.
     */
    public Mono<Boolean> exists(String productId) {
        return reactiveRedisTemplate.hasKey(productPrefix + productId);
    }

    /**
     * Reactive TTL check.
     * Returns Mono<Duration> — Duration.ZERO or negative if expired/missing.
     */
    public Mono<Duration> getTtl(String productId) {
        return reactiveRedisTemplate.getExpire(productPrefix + productId);
    }

    /**
     * Reactive scan for keys matching pattern (non-blocking cursor scan).
     * Unlike KEYS * (blocks server), SCAN is O(1) per call with a cursor.
     */
    public Flux<String> scanKeys(String pattern) {
        return reactiveRedisTemplate.scan(
                org.springframework.data.redis.core.ScanOptions.scanOptions()
                        .match(pattern)
                        .count(100)
                        .build()
        );
    }
}
