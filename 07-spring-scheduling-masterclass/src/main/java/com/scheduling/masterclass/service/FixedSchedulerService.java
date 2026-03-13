package com.scheduling.masterclass.service;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.repository.JobExecutionLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Demonstrates the three core @Scheduled trigger types:
 *
 *  1. fixedRate     — fire every N ms regardless of how long the task took
 *  2. fixedDelay    — wait N ms AFTER the previous execution completes
 *  3. cron          — fire on a cron schedule (6-field Spring cron)
 *  4. initialDelay  — delay the first execution
 *
 * All executions are recorded in JobExecutionLog for observability.
 */
@Service
public class FixedSchedulerService {

    private static final Logger log = LoggerFactory.getLogger(FixedSchedulerService.class);

    private final JobExecutionLogRepository logRepository;
    private final AtomicInteger fixedRateCounter  = new AtomicInteger(0);
    private final AtomicInteger fixedDelayCounter = new AtomicInteger(0);
    private final AtomicInteger cronCounter       = new AtomicInteger(0);

    public FixedSchedulerService(JobExecutionLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    // -------------------------------------------------------------------------
    // 1. Fixed Rate — fires every 10 seconds regardless of duration
    // -------------------------------------------------------------------------

    /**
     * Fixed-rate: next execution starts 10 seconds after the PREVIOUS START,
     * not after completion. If the task takes longer than 10 s, executions pile up
     * in the thread pool queue.
     */
    @Scheduled(fixedRateString  = "${scheduling.fixed-rate.interval-ms:10000}",
               initialDelayString = "${scheduling.initial-delay-ms:5000}")
    public void fixedRateTask() {
        JobExecutionLog audit = JobExecutionLog.start("fixed-rate-task",
                Thread.currentThread().getName());
        logRepository.save(audit);
        try {
            int count = fixedRateCounter.incrementAndGet();
            log.info("[fixedRate] execution #{}", count);
            Thread.sleep(100); // simulate work
            audit.complete();
        } catch (Exception e) {
            audit.fail(e.getMessage());
            log.error("[fixedRate] failed", e);
        } finally {
            logRepository.save(audit);
        }
    }

    // -------------------------------------------------------------------------
    // 2. Fixed Delay — waits 10 seconds AFTER each execution completes
    // -------------------------------------------------------------------------

    /**
     * Fixed-delay: next execution starts N ms after the PREVIOUS COMPLETION.
     * Guarantees sequential execution — no pile-up.
     */
    @Scheduled(fixedDelayString  = "${scheduling.fixed-delay.interval-ms:10000}",
               initialDelayString = "${scheduling.initial-delay-ms:5000}")
    public void fixedDelayTask() {
        JobExecutionLog audit = JobExecutionLog.start("fixed-delay-task",
                Thread.currentThread().getName());
        logRepository.save(audit);
        try {
            int count = fixedDelayCounter.incrementAndGet();
            log.info("[fixedDelay] execution #{}", count);
            Thread.sleep(200); // simulate work
            audit.complete();
        } catch (Exception e) {
            audit.fail(e.getMessage());
            log.error("[fixedDelay] failed", e);
        } finally {
            logRepository.save(audit);
        }
    }

    // -------------------------------------------------------------------------
    // 3. Cron — 6-field Spring cron expression
    // -------------------------------------------------------------------------

    /**
     * Cron expression: "second minute hour day-of-month month day-of-week"
     * "0 * * * * *" = fire at 0 seconds of every minute.
     *
     * Spring cron differs from Unix cron: it has a seconds field at the front.
     */
    @Scheduled(cron = "${scheduling.cron.expression:0 * * * * *}")
    public void cronTask() {
        JobExecutionLog audit = JobExecutionLog.start("cron-task",
                Thread.currentThread().getName());
        logRepository.save(audit);
        try {
            int count = cronCounter.incrementAndGet();
            log.info("[cron] execution #{} at {}", count, Instant.now());
            audit.complete();
        } catch (Exception e) {
            audit.fail(e.getMessage());
            log.error("[cron] failed", e);
        } finally {
            logRepository.save(audit);
        }
    }

    // -------------------------------------------------------------------------
    // Counters for testing
    // -------------------------------------------------------------------------

    public int getFixedRateCount()  { return fixedRateCounter.get(); }
    public int getFixedDelayCount() { return fixedDelayCounter.get(); }
    public int getCronCount()       { return cronCounter.get(); }
    public void resetCounters() {
        fixedRateCounter.set(0);
        fixedDelayCounter.set(0);
        cronCounter.set(0);
    }
}
