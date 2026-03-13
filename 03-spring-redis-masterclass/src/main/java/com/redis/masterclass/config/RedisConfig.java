package com.redis.masterclass.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettucePoolingClientConfiguration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.serializer.*;

import java.time.Duration;

/**
 * Redis Configuration — Concept: Connection Management + Serialization
 *
 * Key decisions:
 *
 *  1. Lettuce (default) vs Jedis
 *     Lettuce is NIO-based, thread-safe, supports reactive API and Sentinel/Cluster
 *     transparently. Jedis uses blocking I/O with connection-per-thread pooling.
 *     → Lettuce is the right choice for modern Spring Boot apps.
 *
 *  2. Serialization strategy
 *     - StringRedisSerializer for keys (human-readable in Redis CLI)
 *     - Jackson2JsonRedisSerializer for values (preserves types, inspectable)
 *     - NEVER use JdkSerializationRedisSerializer for production — generates
 *       opaque binary blobs, incompatible across JVM versions, large payloads.
 *
 *  3. Type safety
 *     GenericJackson2JsonRedisSerializer embeds "@class" metadata in the JSON.
 *     This allows polymorphic deserialization (e.g., List<Product>) but couples
 *     the serialized data to Java class names. Use when value types vary widely.
 *     For single-type caches, prefer Jackson2JsonRedisSerializer<T> with no @class.
 *
 *  4. Connection pooling
 *     LettucePoolingClientConfiguration wraps Lettuce in a commons-pool2 pool.
 *     Critical for high-throughput workloads. Without it, each pipeline call
 *     may block on connection acquisition.
 *
 *  5. Key prefix convention
 *     All keys use "masterclass:" prefix to namespace the app within a shared Redis.
 *     Production tip: use separate databases (db=0,1,2) per environment or namespace.
 */
@Configuration
public class RedisConfig {

    @Value("${spring.data.redis.host:localhost}")
    private String host;

    @Value("${spring.data.redis.port:6379}")
    private int port;

    @Value("${spring.data.redis.password:}")
    private String password;

    @Value("${spring.data.redis.database:0}")
    private int database;

    // ── ObjectMapper ─────────────────────────────────────────────────────────

    /**
     * Dedicated ObjectMapper for Redis serialization.
     * Includes @class type metadata for polymorphic deserialization,
     * JavaTimeModule for LocalDateTime support, and disables
     * WRITE_DATES_AS_TIMESTAMPS to use ISO-8601 strings in JSON.
     */
    @Bean("redisObjectMapper")
    public ObjectMapper redisObjectMapper() {
        // PROPERTY typing embeds "@class" inside each JSON object.
        // Works for single-object caches. For List<Product> caches, use
        // an explicit Jackson2JsonRedisSerializer with JavaType in CacheConfig.
        BasicPolymorphicTypeValidator ptv = BasicPolymorphicTypeValidator
                .builder()
                .allowIfSubType("com.redis.masterclass")
                .allowIfSubType("java.util")
                .allowIfSubType("java.math")
                .allowIfSubType("java.time")
                .build();

        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .activateDefaultTyping(ptv, ObjectMapper.DefaultTyping.NON_FINAL,
                        JsonTypeInfo.As.PROPERTY);
    }

    // ── RedisTemplate<String, Object> ────────────────────────────────────────

    /**
     * Primary RedisTemplate: String keys, JSON-serialized Object values.
     * Used by most services for get/set/delete operations.
     */
    @Bean
    @Primary
    public RedisTemplate<String, Object> redisTemplate(
            RedisConnectionFactory factory,
            ObjectMapper redisObjectMapper) {

        GenericJackson2JsonRedisSerializer jsonSerializer =
                new GenericJackson2JsonRedisSerializer(redisObjectMapper);

        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);
        template.afterPropertiesSet();
        return template;
    }

    // ── StringRedisTemplate ──────────────────────────────────────────────────

    /**
     * StringRedisTemplate: both keys and values are plain strings.
     * Used for: counters (INCR), Lua scripts, rate limiting, simple flags.
     * More efficient than RedisTemplate<String, Object> for string-only ops.
     */
    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory factory) {
        return new StringRedisTemplate(factory);
    }

    // ── ReactiveRedisTemplate ─────────────────────────────────────────────────

    /**
     * ReactiveRedisTemplate for non-blocking operations (Lettuce reactive driver).
     * Returns Mono<T> / Flux<T> — composable with Spring WebFlux or CompletableFuture.
     *
     * Concept: Reactive Redis
     *  - Zero blocking threads; all I/O on Netty event loop
     *  - Backpressure-aware: consumer controls how fast it reads
     *  - Use for: real-time dashboards, large scans, streaming results
     */
    @Bean
    public ReactiveRedisTemplate<String, Object> reactiveRedisTemplate(
            org.springframework.data.redis.connection.ReactiveRedisConnectionFactory factory,
            ObjectMapper redisObjectMapper) {

        GenericJackson2JsonRedisSerializer jsonSerializer =
                new GenericJackson2JsonRedisSerializer(redisObjectMapper);

        RedisSerializationContext<String, Object> context =
                RedisSerializationContext.<String, Object>newSerializationContext(
                        new StringRedisSerializer())
                        .value(jsonSerializer)
                        .hashKey(new StringRedisSerializer())
                        .hashValue(jsonSerializer)
                        .build();

        return new ReactiveRedisTemplate<>(factory, context);
    }
}
