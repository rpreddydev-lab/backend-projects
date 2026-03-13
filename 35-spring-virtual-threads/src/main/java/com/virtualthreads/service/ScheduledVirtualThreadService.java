package com.virtualthreads.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Demonstrates {@code @Scheduled} methods running on virtual threads.
 *
 * Because the {@link com.virtualthreads.config.VirtualThreadConfig#taskScheduler()}
 * bean is a {@link org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler}
 * configured with {@code setVirtualThreads(true)}, every scheduled invocation
 * runs on a fresh virtual thread — not a platform thread from a pool.
 */
@Service
public class ScheduledVirtualThreadService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledVirtualThreadService.class);

    private final AtomicInteger tickCount = new AtomicInteger(0);
    private volatile Instant lastTick;

    /**
     * Heartbeat — runs every 30 seconds and logs virtual-thread info.
     *
     * Fixed-delay is used so we always wait 30 s between completions
     * regardless of execution time.
     */
    @Scheduled(fixedDelay = 30_000, initialDelay = 5_000)
    public void heartbeat() {
        lastTick = Instant.now();
        int count = tickCount.incrementAndGet();
        log.info("Heartbeat #{} at {} — thread: {}", count, lastTick, TaskService.threadInfo());
    }

    /**
     * Simulated slow scheduled task — safe to block on virtual threads.
     *
     * On platform threads, a slow scheduled job monopolises a thread-pool thread.
     * On virtual threads, {@code Thread.sleep} parks the VT and frees the carrier.
     */
    @Scheduled(fixedDelay = 60_000, initialDelay = 10_000)
    public void slowJob() throws InterruptedException {
        log.info("SlowJob starting — thread: {}", TaskService.threadInfo());
        // Simulate slow external API call — virtual thread parks, carrier is freed
        Thread.sleep(500);
        log.info("SlowJob done");
    }

    public int getTickCount() { return tickCount.get(); }
    public Instant getLastTick() { return lastTick; }
}
