package com.redis.masterclass.lock;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * DistributedLockService — Concept: Distributed Locking with Redisson
 *
 * Problem: In a distributed system (multiple app instances), a shared resource
 * (e.g., inventory count, singleton cron job, payment processing) must not
 * be accessed concurrently by more than one process.
 *
 * Redis-based distributed lock (Redlock algorithm):
 *   1. SET key uniqueValue NX PX leaseTimeMs
 *      - NX: only set if key does NOT exist (atomically acquires lock)
 *      - PX: auto-expire after leaseTimeMs (guard against crash, deadlock)
 *   2. On release: Lua script — DEL key only if value == uniqueValue
 *      (prevents releasing another process's lock)
 *
 * Redisson advantages over raw SET NX:
 *   - Watchdog: auto-renews the lease if the thread is still running.
 *     (No need to estimate TTL upfront for long operations.)
 *   - Reentrancy: same thread can acquire the lock multiple times.
 *   - Fairness: RFairLock ensures FIFO ordering of lock waiters.
 *   - Multi-lock: atomically acquire locks on N keys (Redlock across N nodes).
 *
 * Lock types demonstrated:
 *   RLock     — basic non-fair lock
 *   tryLock() — returns false immediately if lock is held (non-blocking)
 *   lock()    — blocks until acquired (or leaseTime expires)
 */
@Service
public class DistributedLockService {

    private static final Logger log = LoggerFactory.getLogger(DistributedLockService.class);

    private final RedissonClient redissonClient;

    public DistributedLockService(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    /**
     * Execute work inside a distributed lock.
     *
     * @param lockKey     Redis key for the lock (e.g., "lock:order:ORDER-001")
     * @param waitTime    max time to wait for the lock (seconds)
     * @param leaseTime   auto-release lock after this time (seconds, -1 = watchdog)
     * @param work        the critical section to execute
     * @return true if lock was acquired and work executed; false if timed out
     */
    public <T> LockResult<T> withLock(String lockKey, long waitTime, long leaseTime,
                                       Supplier<T> work) {
        RLock lock = redissonClient.getLock("masterclass:lock:" + lockKey);
        boolean acquired = false;
        try {
            acquired = lock.tryLock(waitTime, leaseTime, TimeUnit.SECONDS);
            if (!acquired) {
                log.warn("[LOCK] Could not acquire lock: {} within {}s", lockKey, waitTime);
                return LockResult.failed(lockKey);
            }
            log.debug("[LOCK] Acquired: {}", lockKey);
            T result = work.get();
            return LockResult.success(lockKey, result);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("[LOCK] Interrupted waiting for lock: {}", lockKey, e);
            return LockResult.failed(lockKey);
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
                log.debug("[LOCK] Released: {}", lockKey);
            }
        }
    }

    /**
     * Convenience: withLock with default 5s wait, 30s lease.
     */
    public <T> LockResult<T> withLock(String lockKey, Supplier<T> work) {
        return withLock(lockKey, 5, 30, work);
    }

    /**
     * Try-lock without waiting. Returns immediately if lock is unavailable.
     * Good for: "skip this run if another instance is already processing".
     */
    public <T> LockResult<T> tryLockOrSkip(String lockKey, long leaseTime, Supplier<T> work) {
        return withLock(lockKey, 0, leaseTime, work);
    }

    /**
     * Check if a lock is currently held by any process.
     * (Use for observability/debugging only — do not use for logic.)
     */
    public boolean isLocked(String lockKey) {
        return redissonClient.getLock("masterclass:lock:" + lockKey).isLocked();
    }

    /**
     * Force-release a lock (admin/recovery use only).
     */
    public void forceRelease(String lockKey) {
        RLock lock = redissonClient.getLock("masterclass:lock:" + lockKey);
        if (lock.isLocked()) {
            lock.forceUnlock();
            log.warn("[LOCK] Force-released: {}", lockKey);
        }
    }

    // ── Result ────────────────────────────────────────────────────────────────

    public record LockResult<T>(boolean acquired, String lockKey, T result) {
        static <T> LockResult<T> success(String key, T result) {
            return new LockResult<>(true, key, result);
        }
        static <T> LockResult<T> failed(String key) {
            return new LockResult<>(false, key, null);
        }
    }
}
