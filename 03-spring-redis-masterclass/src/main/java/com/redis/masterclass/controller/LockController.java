package com.redis.masterclass.controller;

import com.redis.masterclass.dto.ApiResponse;
import com.redis.masterclass.lock.DistributedLockService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * LockController — Distributed lock demo via REST
 *
 * Demonstrates Redisson RLock (tryLock / withLock / tryLockOrSkip)
 */
@RestController
@RequestMapping("/api/locks")
public class LockController {

    private final DistributedLockService lockService;

    public LockController(DistributedLockService lockService) {
        this.lockService = lockService;
    }

    /**
     * Acquire lock, do work (simulated 2s delay), release.
     * Only one caller at a time can hold this lock.
     */
    @PostMapping("/acquire")
    public ResponseEntity<ApiResponse<Map<String, Object>>> acquire(
            @RequestParam(defaultValue = "demo-lock") String lockKey) {

        DistributedLockService.LockResult<String> result = lockService.withLock(lockKey, () -> {
            // Simulate critical section
            try { Thread.sleep(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return "critical-section-complete";
        });

        Map<String, Object> body = Map.of(
                "lockKey",  result.lockKey(),
                "acquired", result.acquired(),
                "result",   result.result() != null ? result.result() : "n/a"
        );
        return ResponseEntity.ok(ApiResponse.ok(body));
    }

    /**
     * Try to acquire lock — skip if busy (non-blocking).
     */
    @PostMapping("/try-or-skip")
    public ResponseEntity<ApiResponse<Map<String, Object>>> tryOrSkip(
            @RequestParam(defaultValue = "demo-lock") String lockKey) {

        DistributedLockService.LockResult<String> result = lockService.tryLockOrSkip(
                lockKey, 10, () -> "skipped-work-done");

        Map<String, Object> body = Map.of(
                "lockKey",  result.lockKey(),
                "acquired", result.acquired(),
                "message",  result.acquired() ? "Lock acquired, work done" : "Lock busy — skipped"
        );
        return ResponseEntity.ok(ApiResponse.ok(body));
    }

    @GetMapping("/status/{lockKey}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> status(@PathVariable String lockKey) {
        boolean locked = lockService.isLocked(lockKey);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("lockKey", lockKey, "isLocked", locked)));
    }

    @DeleteMapping("/force-release/{lockKey}")
    public ResponseEntity<ApiResponse<String>> forceRelease(@PathVariable String lockKey) {
        lockService.forceRelease(lockKey);
        return ResponseEntity.ok(ApiResponse.ok("Lock force-released: " + lockKey, "ok"));
    }
}
