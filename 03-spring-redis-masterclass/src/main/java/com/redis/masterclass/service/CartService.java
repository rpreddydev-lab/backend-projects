package com.redis.masterclass.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.redis.masterclass.model.CartItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * CartService — Concept: Redis Hash Data Structure
 *
 * Each user's cart is stored as a Redis HASH:
 *
 *   Key:    masterclass:cart:<userId>
 *   Fields: <productId> → JSON-serialized CartItem
 *
 * Why Hash instead of JSON string?
 *  - HGET/HSET update a single field without deserializing the whole object.
 *  - HDEL removes one item without rewriting the cart.
 *  - HGETALL loads the whole cart in one RTT.
 *  - HINCRBY atomically increments quantity for a product.
 *  - More memory-efficient for small hashes (ziplist encoding under 128 fields).
 *
 * Hash commands demonstrated:
 *   HSET   — add/update item
 *   HGET   — get single item
 *   HGETALL — load full cart
 *   HDEL   — remove item
 *   HEXISTS — check if item present
 *   HLEN   — count items
 *   EXPIRE — set cart TTL
 */
@Service
public class CartService {

    private static final Logger log = LoggerFactory.getLogger(CartService.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.redis.keys.cart:masterclass:cart:}")
    private String cartKeyPrefix;

    @Value("${app.redis.ttl.cart:3600}")
    private long cartTtlSeconds;

    public CartService(RedisTemplate<String, Object> redisTemplate,
                       ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    private String cartKey(String userId) {
        return cartKeyPrefix + userId;
    }

    /**
     * Add or update an item in the user's cart.
     * HSET key field value — O(1)
     */
    public void addItem(String userId, CartItem item) {
        String key = cartKey(userId);
        redisTemplate.opsForHash().put(key, item.getProductId(), item);
        // Refresh TTL on every modification
        redisTemplate.expire(key, Duration.ofSeconds(cartTtlSeconds));
        log.debug("[CART] HSET {}:{} qty={}", key, item.getProductId(), item.getQuantity());
    }

    /**
     * Get a single cart item.
     * HGET key field — O(1)
     */
    public CartItem getItem(String userId, String productId) {
        Object value = redisTemplate.opsForHash().get(cartKey(userId), productId);
        return value instanceof CartItem item ? item : null;
    }

    /**
     * Get all items in the cart.
     * HGETALL key — O(N) where N = number of fields
     */
    public List<CartItem> getCart(String userId) {
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(cartKey(userId));
        List<CartItem> items = new ArrayList<>();
        for (Object value : entries.values()) {
            if (value instanceof CartItem item) {
                items.add(item);
            }
        }
        return items;
    }

    /**
     * Remove a single item from the cart.
     * HDEL key field — O(1)
     */
    public void removeItem(String userId, String productId) {
        redisTemplate.opsForHash().delete(cartKey(userId), productId);
        log.debug("[CART] HDEL {}:{}", cartKey(userId), productId);
    }

    /**
     * Clear the entire cart.
     * DEL key — O(1)
     */
    public void clearCart(String userId) {
        redisTemplate.delete(cartKey(userId));
        log.debug("[CART] DEL {}", cartKey(userId));
    }

    /**
     * Check if a product is in the cart.
     * HEXISTS key field — O(1)
     */
    public boolean hasItem(String userId, String productId) {
        return Boolean.TRUE.equals(
                redisTemplate.opsForHash().hasKey(cartKey(userId), productId));
    }

    /**
     * Count items in the cart.
     * HLEN key — O(1)
     */
    public long itemCount(String userId) {
        return redisTemplate.opsForHash().size(cartKey(userId));
    }

    /**
     * Get TTL remaining on the cart.
     * TTL key — O(1)
     */
    public long getCartTtl(String userId) {
        Long ttl = redisTemplate.getExpire(cartKey(userId));
        return ttl != null ? ttl : -1;
    }
}
