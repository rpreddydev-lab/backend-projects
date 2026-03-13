package com.reportmaster.service;

import com.reportmaster.config.ReportProperties;
import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.dto.ReportRequest;
import com.reportmaster.generator.ReportDataContext;
import com.reportmaster.generator.ReportGenerator;
import com.reportmaster.generator.ReportGeneratorFactory;
import com.reportmaster.repository.ReportJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Handles async (background) report execution.
 * Called by ReportService for requests that exceed maxSyncRows.
 */
@Service
public class AsyncReportService {

    private static final Logger log = LoggerFactory.getLogger(AsyncReportService.class);

    private final ReportJobRepository    jobRepo;
    private final DataFetchService       dataFetch;
    private final ReportGeneratorFactory factory;
    private final ReportStorageService   storage;
    private final ReportProperties       props;

    public AsyncReportService(ReportJobRepository jobRepo,
                              DataFetchService dataFetch,
                              ReportGeneratorFactory factory,
                              ReportStorageService storage,
                              ReportProperties props) {
        this.jobRepo    = jobRepo;
        this.dataFetch  = dataFetch;
        this.factory    = factory;
        this.storage    = storage;
        this.props      = props;
    }

    @Async("reportTaskExecutor")
    @Retryable(maxAttempts = 2, backoff = @Backoff(delay = 2000))
    @Transactional
    public void executeAsync(ReportJob job, ReportRequest request) {
        String jobId = job.getId();
        log.info("Starting async report generation for job {}", jobId);

        // Mark as RUNNING
        job.setStatus(ReportStatus.RUNNING);
        job.setStartedAt(Instant.now());
        job.setUpdatedAt(Instant.now());
        jobRepo.save(job);

        long startMs = System.currentTimeMillis();
        try {
            ReportDataContext ctx = dataFetch.fetch(job, request);
            ReportGenerator gen = factory.getGenerator(job.getFormat());
            byte[] bytes = gen.generate(ctx, job);

            String path = storage.store(jobId, gen.fileExtension(), bytes);
            long durationMs = System.currentTimeMillis() - startMs;

            job.setStatus(ReportStatus.COMPLETED);
            job.setStoragePath(path);
            job.setRowCount((long) ctx.getRows().size());
            job.setFileSizeBytes((long) bytes.length);
            job.setDurationMs(durationMs);
            job.setCompletedAt(Instant.now());
            job.setExpiresAt(Instant.now().plusSeconds(props.getRetentionHours() * 3600L));
            job.setUpdatedAt(Instant.now());
            jobRepo.save(job);

            log.info("Async job {} COMPLETED in {}ms, {} rows, {} bytes", jobId, durationMs, ctx.getRows().size(), bytes.length);

        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - startMs;
            log.error("Async job {} FAILED after {}ms: {}", jobId, durationMs, e.getMessage(), e);

            job.setStatus(ReportStatus.FAILED);
            job.setErrorMessage(truncate(e.getMessage(), 1000));
            job.setDurationMs(durationMs);
            job.setCompletedAt(Instant.now());
            job.setUpdatedAt(Instant.now());
            jobRepo.save(job);
            throw e;
        }
    }

    private String truncate(String s, int max) {
        if (s == null) return "Unknown error";
        return s.length() > max ? s.substring(0, max) : s;
    }
}
