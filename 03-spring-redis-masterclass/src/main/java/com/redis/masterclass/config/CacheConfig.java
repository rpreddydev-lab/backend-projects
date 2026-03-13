package com.redis.masterclass.config;

import com.redis.masterclass.model.Product;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;

/**
 * Cache Configuration — Concept: Spring @Cacheable Abstraction
 *
 * @Cacheable, @CachePut, @CacheEvict integrate Spring's caching layer
 * with Redis as the backing store. Each cache name maps to a Redis key
 * prefix with its own TTL.
 *
 * Cache names and TTLs:
 *   products      — 10 minutes  (product detail pages)
 *   product-list  — 2 minutes   (frequently updated listing)
 *   cart          — 60 minutes  (user cart)
 *   user-profile  — 30 minutes
 *   rate-limit    — 1 minute    (used by rate limiter)
 *
 * Key anatomy:   <cacheName>::<key>
 * e.g.:          products::PROD-001
 *
 * Cache-aside vs Write-through:
 *   @Cacheable  = cache-aside (read: check cache first, miss → load + store)
 *   @CachePut   = write-through (write: always update cache + return value)
 *   @CacheEvict = cache invalidation on write/delete
 *
 * Null caching:
 *   disableCachingNullValues() is set — avoids caching 404 responses
 *   which would mask real data appearing later.
 *
 * Serialization strategy for typed collections:
 *   GenericJackson2JsonRedisSerializer embeds "@class" per element, but
 *   deserializes against Object.class — this fails for root-level collections
 *   because Jackson cannot infer the outer List type from bytes alone.
 *
 *   For the "product-list" cache we use Jackson2JsonRedisSerializer with
 *   an explicit JavaType (List<Product>) so Jackson knows the outer type
 *   on deserialization. This is the recommended production approach for
 *   caches that return typed collections.
 */
@Configuration
public class CacheConfig {

    @Value("${app.redis.ttl.product:600}")
    private long productTtlSeconds;

    @Value("${app.redis.ttl.cart:3600}")
    private long cartTtlSeconds;

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory factory, ObjectMapper redisObjectMapper) {

        // Generic serializer — used for single-object caches (products, cart, etc.)
        // GenericJackson2JsonRedisSerializer embeds "@class" so deserialize(Object.class)
        // works for non-collection return types.
        GenericJackson2JsonRedisSerializer genericSerializer =
                new GenericJackson2JsonRedisSerializer(redisObjectMapper);

        // Typed serializer for List<Product> — explicitly tells Jackson the outer type.
        // Jackson2JsonRedisSerializer does NOT embed "@class"; instead it deserializes
        // against the declared JavaType, so List<Product> is reconstructed correctly.
        //
        // We use a plain ObjectMapper here (without activateDefaultTyping) because
        // the JavaType hint makes type-id metadata unnecessary.
        ObjectMapper plainMapper = new ObjectMapper()
                .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
                .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        JavaType listProductType = plainMapper.getTypeFactory()
                .constructCollectionType(List.class, Product.class);
        Jackson2JsonRedisSerializer<List<Product>> listSerializer =
                new Jackson2JsonRedisSerializer<>(plainMapper, listProductType);

        // Default configuration applied to all caches unless overridden
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration
                .defaultCacheConfig()
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(genericSerializer))
                .entryTtl(Duration.ofSeconds(productTtlSeconds))
                .disableCachingNullValues()          // never cache null — avoid stale misses
                .prefixCacheNameWith("masterclass:"); // key: masterclass:products::PROD-001

        // product-list cache uses the typed List<Product> serializer
        RedisCacheConfiguration listConfig = RedisCacheConfiguration
                .defaultCacheConfig()
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(listSerializer))
                .entryTtl(Duration.ofMinutes(2))
                .disableCachingNullValues()
                .prefixCacheNameWith("masterclass:");

        return RedisCacheManager.builder(factory)
                .cacheDefaults(defaultConfig)
                // Per-cache TTL overrides
                .withCacheConfiguration("products",
                        defaultConfig.entryTtl(Duration.ofSeconds(productTtlSeconds)))
                .withCacheConfiguration("product-list", listConfig)
                .withCacheConfiguration("cart",
                        defaultConfig.entryTtl(Duration.ofSeconds(cartTtlSeconds)))
                .withCacheConfiguration("user-profile",
                        defaultConfig.entryTtl(Duration.ofMinutes(30)))
                .withCacheConfiguration("rate-limit",
                        defaultConfig.entryTtl(Duration.ofMinutes(1)))
                .transactionAware()     // flush pending MULTI/EXEC cache ops in transactions
                .build();
    }
}
