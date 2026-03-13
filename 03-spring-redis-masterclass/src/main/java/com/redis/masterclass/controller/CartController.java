package com.redis.masterclass.controller;

import com.redis.masterclass.dto.ApiResponse;
import com.redis.masterclass.model.CartItem;
import com.redis.masterclass.service.CartService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * CartController — Redis Hash operations via REST
 *
 * Demonstrates HSET / HGET / HGETALL / HDEL / HLEN / HEXISTS / DEL
 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<List<CartItem>>> getCart(@PathVariable String userId) {
        List<CartItem> items = cartService.getCart(userId);
        return ResponseEntity.ok(ApiResponse.ok(items));
    }

    @PostMapping("/{userId}/items")
    public ResponseEntity<ApiResponse<String>> addItem(
            @PathVariable String userId,
            @RequestBody CartItem item) {
        cartService.addItem(userId, item);
        return ResponseEntity.ok(ApiResponse.ok("Item added to cart", "ok"));
    }

    @GetMapping("/{userId}/items/{productId}")
    public ResponseEntity<ApiResponse<CartItem>> getItem(
            @PathVariable String userId,
            @PathVariable String productId) {
        CartItem item = cartService.getItem(userId, productId);
        if (item == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(ApiResponse.ok(item));
    }

    @DeleteMapping("/{userId}/items/{productId}")
    public ResponseEntity<ApiResponse<String>> removeItem(
            @PathVariable String userId,
            @PathVariable String productId) {
        cartService.removeItem(userId, productId);
        return ResponseEntity.ok(ApiResponse.ok("Item removed", "ok"));
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<ApiResponse<String>> clearCart(@PathVariable String userId) {
        cartService.clearCart(userId);
        return ResponseEntity.ok(ApiResponse.ok("Cart cleared", "ok"));
    }

    @GetMapping("/{userId}/count")
    public ResponseEntity<ApiResponse<Map<String, Object>>> cartStats(@PathVariable String userId) {
        long count = cartService.itemCount(userId);
        long ttl   = cartService.getCartTtl(userId);
        BigDecimal total = cartService.getCart(userId).stream()
                .map(CartItem::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> stats = Map.of(
                "userId", userId,
                "itemCount", count,
                "totalAmount", total,
                "ttlSeconds", ttl
        );
        return ResponseEntity.ok(ApiResponse.ok(stats));
    }
}
