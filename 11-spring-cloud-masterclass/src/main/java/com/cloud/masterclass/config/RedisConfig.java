package com.cloud.masterclass.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Redis Configuration (maps to AWS ElastiCache Redis in production).
 *
 * <p>Key concepts:
 * <ul>
 *   <li>JSON serialisation — cache entries are human-readable in Redis CLI</li>
 *   <li>Per-cache TTL — orders cache for 5 min, customer orders for 2 min</li>
 *   <li>null-values caching — prevents cache stampede on missing data</li>
 *   <li>Key prefix — {@code masterclass::} namespace avoids key collision</li>
 * </ul>
 *
 * <p><strong>AWS ElastiCache notes:</strong>
 * <ul>
 *   <li>Use cluster mode for horizontal scaling</li>
 *   <li>Enable in-transit encryption (TLS) and auth token for security</li>
 *   <li>Set {@code spring.redis.ssl=true} and provide the cluster endpoint</li>
 *   <li>ElastiCache Redis does NOT support all Redis commands — avoid KEYS, SCAN with patterns</li>
 * </ul>
 */
@Configuration
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true", matchIfMissing = true)
public class RedisConfig {

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${spring.data.redis.host:localhost}")
    private String redisHost;

    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @Bean
    public LettuceConnectionFactory redisConnectionFactory() {
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration(redisHost, redisPort);
        return new LettuceConnectionFactory(config);
    }

    /**
     * RedisTemplate with JSON serialisation for manual cache operations.
     * Used in services that need more control than @Cacheable provides.
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        GenericJackson2JsonRedisSerializer jsonSerializer =
                new GenericJackson2JsonRedisSerializer(objectMapper);
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);
        template.afterPropertiesSet();
        return template;
    }

    /**
     * RedisCacheManager — configures Spring @Cacheable / @CacheEvict / @CachePut.
     *
     * <p>Cache names and their TTLs:
     * <ul>
     *   <li>{@code orders} — individual order by reference: 5 minutes</li>
     *   <li>{@code customer-orders} — all orders for a customer: 2 minutes</li>
     *   <li>{@code order-stats} — aggregated stats: 1 minute</li>
     * </ul>
     */
    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        // Default config — applies to any cache not explicitly configured below
        GenericJackson2JsonRedisSerializer jsonSerializer =
                new GenericJackson2JsonRedisSerializer(objectMapper);
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(5))
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(
                        new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(
                        jsonSerializer))
                .disableCachingNullValues()  // don't cache null — let it fall through to DB
                .prefixCacheNameWith("masterclass::");

        // Per-cache configurations
        Map<String, RedisCacheConfiguration> cacheConfigs = new HashMap<>();
        cacheConfigs.put("orders", defaultConfig.entryTtl(Duration.ofMinutes(5)));
        cacheConfigs.put("customer-orders", defaultConfig.entryTtl(Duration.ofMinutes(2)));
        cacheConfigs.put("order-stats", defaultConfig.entryTtl(Duration.ofMinutes(1)));

        return RedisCacheManager.builder(factory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigs)
                .build();
    }
}
