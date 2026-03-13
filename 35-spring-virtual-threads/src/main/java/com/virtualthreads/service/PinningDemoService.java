package com.virtualthreads.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.Callable;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Demonstrates the carrier-thread pinning problem and how to avoid it,
 * plus ThreadLocal context propagation with virtual threads.
 *
 * <h3>What is pinning?</h3>
 * A virtual thread is mounted on a carrier (platform) thread. When a virtual
 * thread enters a {@code synchronized} block and blocks, the JDK cannot unmount
 * it from the carrier — the carrier is "pinned" and unavailable for other VTs.
 *
 * <h3>Solution</h3>
 * Replace {@code synchronized} with {@link ReentrantLock}. When a VT blocks on
 * a {@code ReentrantLock}, the JDK parks the VT and releases the carrier.
 *
 * <h3>ThreadLocal with virtual threads</h3>
 * {@code ThreadLocal} works fine with virtual threads. Each VT gets its own
 * copy — but because VTs are cheap and numerous, {@code ThreadLocal} values
 * should be small (no large object caches per VT). Always clear the value
 * when the task is done to avoid memory leaks.
 */
@Service
public class PinningDemoService {

    private static final Logger log = LoggerFactory.getLogger(PinningDemoService.class);

    // ── Safe: ReentrantLock ───────────────────────────────────────────────

    private final ReentrantLock safeLock = new ReentrantLock();
    private long safeSum = 0;

    /**
     * Adds {@code value} to a shared sum using {@link ReentrantLock}.
     * Virtual threads waiting here park without pinning the carrier.
     */
    public long addSafe(long value) {
        safeLock.lock();
        try {
            safeSum += value;
            try { Thread.sleep(1); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return safeSum;
        } finally {
            safeLock.unlock();
        }
    }

    // ── Pinning anti-pattern: synchronized ───────────────────────────────

    private long pinnedSum = 0;

    /**
     * ⚠️ Anti-pattern: {@code synchronized} blocks in VTs pin the carrier thread.
     * Kept here intentionally to demonstrate the pitfall.
     * In production, replace with {@link ReentrantLock}.
     */
    public synchronized long addPinned(long value) {
        pinnedSum += value;
        try { Thread.sleep(1); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return pinnedSum;
    }

    // ── ThreadLocal context propagation ──────────────────────────────────

    /**
     * A per-thread request ID. Works correctly with virtual threads:
     * each VT gets its own copy, independent of carrier threads.
     */
    private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

    /**
     * Sets the request ID for the duration of {@code task}, then clears it.
     */
    public String runWithRequestId(String requestId, Callable<String> task) throws Exception {
        REQUEST_ID.set(requestId);
        try {
            return task.call();
        } finally {
            REQUEST_ID.remove(); // always clear to prevent leaks
        }
    }

    /** Returns the current thread's request ID, or {@code "<unbound>"} if not set. */
    public String currentRequestId() {
        String id = REQUEST_ID.get();
        return id != null ? id : "<unbound>";
    }

    // ── Benchmark helpers ─────────────────────────────────────────────────

    public long getSafeSum()   { return safeSum; }
    public long getPinnedSum() { return pinnedSum; }
    public void resetSums()    { safeSum = 0; pinnedSum = 0; }
}
