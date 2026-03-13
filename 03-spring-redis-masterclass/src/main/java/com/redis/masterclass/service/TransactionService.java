package com.redis.masterclass.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/**
 * TransactionService — Concept: Redis Transactions (MULTI / EXEC)
 *
 * Redis transactions execute a queue of commands atomically:
 *
 *   MULTI         — start a transaction (commands queue up, not executed yet)
 *   command1      — queued (returns QUEUED, not the result)
 *   command2      — queued
 *   EXEC          — atomically execute all queued commands; returns array of results
 *   DISCARD       — abort the transaction
 *
 * WATCH (optimistic locking):
 *   WATCH key     — mark key for optimistic locking
 *   MULTI ... EXEC — if the watched key changed since WATCH, EXEC returns nil (abort)
 *   → Retry the whole transaction (CAS loop)
 *
 * Limitations vs SQL transactions:
 *  - NO rollback on runtime errors (e.g., wrong type operation). Commands that
 *    succeed are committed even if others fail.
 *  - NO isolation between commands within MULTI (all commands read pre-EXEC state).
 *  - In a cluster: all keys must hash to the same slot ({hash-tag}).
 *
 * Spring integration:
 *   SessionCallback<T> executes inside a single connection with
 *   MULTI/EXEC wrapping. Use setEnableTransactionSupport(true) on the template.
 *
 * When to use:
 *  - Atomic multi-key updates (increment + set + expire together)
 *  - Preventing partial writes when writing several related keys
 *  - Use Lua scripts instead when you need conditional logic inside the "transaction"
 */
@Service
public class TransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    public TransactionService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        // Enable transaction support so SessionCallback uses MULTI/EXEC
        this.redisTemplate.setEnableTransactionSupport(true);
    }

    /**
     * Transfer "credits" from one user to another atomically using MULTI/EXEC.
     *
     * Both DECRBY and INCRBY happen in the same transaction — either both
     * apply or neither does (assuming no runtime errors).
     */
    public List<Object> transferCredits(String fromUser, String toUser, long amount) {
        String fromKey = "masterclass:credits:" + fromUser;
        String toKey   = "masterclass:credits:" + toUser;

        return redisTemplate.execute(new SessionCallback<List<Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public List<Object> execute(org.springframework.data.redis.core.RedisOperations ops) {
                ops.multi();
                ops.opsForValue().decrement(fromKey, amount);
                ops.opsForValue().increment(toKey, amount);
                return ops.exec();
            }
        });
    }

    /**
     * Atomically initialize a counter if it doesn't exist and set TTL.
     * MULTI + SETNX + EXPIRE + EXEC guarantees no race condition between
     * the "does it exist?" check and the "set it" command.
     */
    public List<Object> initCounterIfAbsent(String key, long initialValue, Duration ttl) {
        return redisTemplate.execute(new SessionCallback<List<Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public List<Object> execute(org.springframework.data.redis.core.RedisOperations ops) {
                ops.multi();
                ops.opsForValue().setIfAbsent(key, String.valueOf(initialValue));
                ops.expire(key, ttl);
                return ops.exec();
            }
        });
    }

    /**
     * Atomic product inventory reservation:
     *   1. Decrement stock
     *   2. Set reservation key with TTL
     *   3. Increment sold counter
     * All in one MULTI/EXEC.
     */
    public List<Object> reserveInventory(String productId, int quantity, String reservationId) {
        String stockKey       = "masterclass:stock:" + productId;
        String reservationKey = "masterclass:reservation:" + reservationId;
        String soldKey        = "masterclass:sold:" + productId;

        return redisTemplate.execute(new SessionCallback<List<Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public List<Object> execute(org.springframework.data.redis.core.RedisOperations ops) {
                ops.multi();
                ops.opsForValue().decrement(stockKey, quantity);
                ops.opsForValue().set(reservationKey, productId + ":" + quantity,
                        Duration.ofMinutes(15));
                ops.opsForValue().increment(soldKey, quantity);
                return ops.exec();
            }
        });
    }

    /**
     * Set a user's credit balance.
     * INCR ensures it's initialized.
     */
    public void setCredits(String userId, long amount) {
        redisTemplate.opsForValue().set("masterclass:credits:" + userId, String.valueOf(amount));
    }

    /**
     * Get a user's current credits.
     */
    public Long getCredits(String userId) {
        Object val = redisTemplate.opsForValue().get("masterclass:credits:" + userId);
        if (val == null) return 0L;
        return Long.parseLong(val.toString());
    }
}
