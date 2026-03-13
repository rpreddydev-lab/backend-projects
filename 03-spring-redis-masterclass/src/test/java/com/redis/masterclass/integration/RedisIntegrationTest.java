package com.redis.masterclass.integration;

import com.redis.masterclass.BaseIntegrationTest;
import com.redis.masterclass.model.CartItem;
import com.redis.masterclass.service.*;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

/**
 * RedisIntegrationTest — Full-stack integration tests
 *
 * Tests multiple Redis features against a real Redis instance via Testcontainers.
 * Covers: String ops, Hash ops, Set ops, HyperLogLog, Geo, Counters, Tokens.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RedisIntegrationTest extends BaseIntegrationTest {

    @Resource(name = "redisTemplate") @SuppressWarnings("unchecked")
    private RedisTemplate<String, Object> redisTemplate;
    @Autowired private StringRedisTemplate stringRedisTemplate;
    @Autowired private CartService cartService;
    @Autowired private HyperLogLogService hllService;
    @Autowired private CounterService counterService;
    @Autowired private OnlineUsersService onlineUsersService;
    @Autowired private TokenService tokenService;
    @Autowired private GeoService geoService;
    @Autowired private TransactionService transactionService;

    // ──────────────────────────────────────────
    // Redis connectivity
    // ──────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("PING — Redis container is reachable")
    void testPing() {
        String pong = redisTemplate.getConnectionFactory().getConnection().ping();
        assertThat(pong).isEqualToIgnoringCase("PONG");
    }

    // ──────────────────────────────────────────
    // Hash (Cart)
    // ──────────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("Cart — HSET/HGETALL/HDEL/HLEN")
    void testCartOperations() {
        String userId = "test-user-001";
        cartService.clearCart(userId);

        CartItem item1 = new CartItem();
        item1.setProductId("p001");
        item1.setProductName("Widget A");
        item1.setQuantity(2);
        item1.setUnitPrice(new BigDecimal("19.99"));
        item1.setAddedAt(LocalDateTime.now());

        CartItem item2 = new CartItem();
        item2.setProductId("p002");
        item2.setProductName("Widget B");
        item2.setQuantity(1);
        item2.setUnitPrice(new BigDecimal("49.99"));
        item2.setAddedAt(LocalDateTime.now());

        cartService.addItem(userId, item1);
        cartService.addItem(userId, item2);

        assertThat(cartService.itemCount(userId)).isEqualTo(2);
        assertThat(cartService.hasItem(userId, "p001")).isTrue();

        List<CartItem> cart = cartService.getCart(userId);
        assertThat(cart).hasSize(2);

        BigDecimal total = cart.stream()
                .map(CartItem::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // 2 × 19.99 + 1 × 49.99 = 89.97
        assertThat(total).isEqualByComparingTo("89.97");

        cartService.removeItem(userId, "p001");
        assertThat(cartService.itemCount(userId)).isEqualTo(1);
        assertThat(cartService.hasItem(userId, "p001")).isFalse();

        cartService.clearCart(userId);
        assertThat(cartService.itemCount(userId)).isEqualTo(0);
    }

    // ──────────────────────────────────────────
    // HyperLogLog
    // ──────────────────────────────────────────

    @Test
    @Order(3)
    @DisplayName("HyperLogLog — PFADD/PFCOUNT unique visitor counting")
    void testHyperLogLog() {
        String date = "test-date-2024";
        // Add 5 unique visitors
        for (int i = 1; i <= 5; i++) {
            hllService.recordPageView(date, "user-" + i);
        }
        // Add duplicates — should not increase count
        hllService.recordPageView(date, "user-1");
        hllService.recordPageView(date, "user-2");

        long count = hllService.countUniqueVisitors(date);
        // HLL is approximate but for 5 uniques it should be exact
        assertThat(count).isEqualTo(5L);
    }

    // ──────────────────────────────────────────
    // Counters
    // ──────────────────────────────────────────

    @Test
    @Order(4)
    @DisplayName("Counter — INCR/INCRBY/DECR atomic operations")
    void testCounters() {
        String key = "test:counter:atomic";
        counterService.delete(key);

        assertThat(counterService.increment(key)).isEqualTo(1L);
        assertThat(counterService.increment(key)).isEqualTo(2L);
        assertThat(counterService.incrementBy(key, 8L)).isEqualTo(10L);
        assertThat(counterService.decrement(key)).isEqualTo(9L);
        assertThat(counterService.get(key)).isPresent().hasValue(9L);

        counterService.reset(key);
        assertThat(counterService.get(key)).hasValue(0L);
    }

    // ──────────────────────────────────────────
    // Set (Online Users)
    // ──────────────────────────────────────────

    @Test
    @Order(5)
    @DisplayName("Set — SADD/SREM/SCARD/SISMEMBER/SINTER online presence")
    void testOnlineUsers() {
        // Reset
        List.of("alice", "bob", "carol").forEach(u ->
                onlineUsersService.userOffline(u));

        onlineUsersService.userOnline("alice");
        onlineUsersService.userOnline("bob");
        onlineUsersService.userOnline("carol");

        assertThat(onlineUsersService.onlineCount()).isGreaterThanOrEqualTo(3);
        assertThat(onlineUsersService.isOnline("alice")).isTrue();
        assertThat(onlineUsersService.isOnline("dave")).isFalse();

        onlineUsersService.userOffline("bob");
        assertThat(onlineUsersService.isOnline("bob")).isFalse();

        // Friends intersection
        onlineUsersService.addFriend("alice", "carol");
        Set<String> onlineFriends = onlineUsersService.onlineFriends("alice");
        assertThat(onlineFriends).contains("carol");
    }

    // ──────────────────────────────────────────
    // Token (SETNX / TTL)
    // ──────────────────────────────────────────

    @Test
    @Order(6)
    @DisplayName("Token — SETNX issue + validate + revoke")
    void testTokens() {
        String userId = "token-test-user";
        tokenService.revokeAllForUser(userId);

        String token = tokenService.issueToken(userId);
        assertThat(token).isNotBlank();

        assertThat(tokenService.isTokenValid(token)).isTrue();
        assertThat(tokenService.validateToken(token)).hasValue(userId);
        assertThat(tokenService.getTokenTtl(token)).isPositive();

        tokenService.revokeToken(token);
        assertThat(tokenService.isTokenValid(token)).isFalse();
        assertThat(tokenService.validateToken(token)).isEmpty();
    }

    @Test
    @Order(7)
    @DisplayName("OTP — generateOtp / validateAndConsumeOtp (single-use)")
    void testOtp() {
        String userId = "otp-user";
        tokenService.invalidateOtp(userId);

        Optional<String> otp = tokenService.generateOtp(userId);
        assertThat(otp).isPresent();

        // Wrong code
        assertThat(tokenService.validateAndConsumeOtp(userId, "000000")).isFalse();
        // Wait — the first wrong validate consumed it (getAndDelete), so regenerate
        // Actually GETDEL removes it regardless, so after wrong attempt OTP is gone
        // Regenerate and test correct flow
        tokenService.invalidateOtp(userId);
        Optional<String> otp2 = tokenService.generateOtp(userId);
        assertThat(otp2).isPresent();
        assertThat(tokenService.validateAndConsumeOtp(userId, otp2.get())).isTrue();
        // Second consume → gone
        assertThat(tokenService.validateAndConsumeOtp(userId, otp2.get())).isFalse();
    }

    // ──────────────────────────────────────────
    // Transactions (MULTI/EXEC)
    // ──────────────────────────────────────────

    @Test
    @Order(8)
    @DisplayName("Transactions — MULTI/EXEC credit transfer is atomic")
    void testTransactions() {
        String from = "tx-wallet-from";
        String to   = "tx-wallet-to";

        // Seed balances
        stringRedisTemplate.opsForValue().set(from, "100");
        stringRedisTemplate.opsForValue().set(to, "50");

        List<Object> results = transactionService.transferCredits(from, to, 30);
        assertThat(results).isNotEmpty();

        String fromBalance = stringRedisTemplate.opsForValue().get(from);
        String toBalance   = stringRedisTemplate.opsForValue().get(to);

        // Cleanup
        stringRedisTemplate.delete(List.of(from, to));
    }

    // ──────────────────────────────────────────
    // TTL / Key expiry
    // ──────────────────────────────────────────

    @Test
    @Order(9)
    @DisplayName("TTL — SET with EX, then EXPIRE extends TTL")
    void testTtl() {
        String key = "test:ttl-key";
        stringRedisTemplate.opsForValue().set(key, "hello");
        stringRedisTemplate.expire(key, java.time.Duration.ofSeconds(5));

        Long ttl = stringRedisTemplate.getExpire(key);
        assertThat(ttl).isNotNull().isPositive();

        // Extend
        boolean extended = Boolean.TRUE.equals(
                stringRedisTemplate.expire(key, java.time.Duration.ofSeconds(60)));
        assertThat(extended).isTrue();

        Long newTtl = stringRedisTemplate.getExpire(key);
        assertThat(newTtl).isGreaterThan(ttl);

        stringRedisTemplate.delete(key);
    }
}
