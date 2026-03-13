package com.reportmaster.service;

import com.reportmaster.config.ReportProperties;
import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.dto.*;
import com.reportmaster.generator.ReportDataContext;
import com.reportmaster.generator.ReportGenerator;
import com.reportmaster.generator.ReportGeneratorFactory;
import com.reportmaster.repository.ReportJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);

    private final ReportJobRepository    jobRepo;
    private final DataFetchService       dataFetch;
    private final ReportGeneratorFactory factory;
    private final ReportStorageService   storage;
    private final AsyncReportService     asyncService;
    private final ReportProperties       props;

    public ReportService(ReportJobRepository jobRepo,
                         DataFetchService dataFetch,
                         ReportGeneratorFactory factory,
                         ReportStorageService storage,
                         AsyncReportService asyncService,
                         ReportProperties props) {
        this.jobRepo      = jobRepo;
        this.dataFetch    = dataFetch;
        this.factory      = factory;
        this.storage      = storage;
        this.asyncService = asyncService;
        this.props        = props;
    }

    // ── Generate (sync or async) ──────────────────────────────────────────
    @Transactional
    public ReportJobDto generate(ReportRequest request) {
        ReportJob job = buildJob(request);
        jobRepo.save(job);

        if (request.async()) {
            log.info("Queuing async report job {} ({})", job.getId(), request.reportType());
            asyncService.executeAsync(job, request);
            return ReportJobDto.from(job);
        }

        // Sync — run inline
        log.info("Running sync report job {} ({})", job.getId(), request.reportType());
        long startMs = System.currentTimeMillis();
        try {
            ReportDataContext ctx = dataFetch.fetch(job, request);

            if (ctx.getRows().size() > props.getMaxSyncRows()) {
                // Auto-promote to async
                log.info("Row count {} exceeds maxSyncRows {}, promoting to async", ctx.getRows().size(), props.getMaxSyncRows());
                job.setStatus(ReportStatus.QUEUED);
                jobRepo.save(job);
                asyncService.executeAsync(job, request);
                return ReportJobDto.from(job);
            }

            ReportGenerator gen = factory.getGenerator(job.getFormat());
            byte[] bytes = gen.generate(ctx, job);
            String path = storage.store(job.getId(), gen.fileExtension(), bytes);
            long duration = System.currentTimeMillis() - startMs;

            job.setStatus(ReportStatus.COMPLETED);
            job.setStoragePath(path);
            job.setRowCount((long) ctx.getRows().size());
            job.setFileSizeBytes((long) bytes.length);
            job.setDurationMs(duration);
            job.setStartedAt(Instant.now().minusMillis(duration));
            job.setCompletedAt(Instant.now());
            job.setExpiresAt(Instant.now().plusSeconds(props.getRetentionHours() * 3600L));
            job.setUpdatedAt(Instant.now());
            jobRepo.save(job);

            log.info("Sync job {} COMPLETED in {}ms", job.getId(), duration);
            return ReportJobDto.from(job);

        } catch (Exception e) {
            log.error("Sync job {} FAILED: {}", job.getId(), e.getMessage(), e);
            job.setStatus(ReportStatus.FAILED);
            job.setErrorMessage(e.getMessage() == null ? "Unknown" : e.getMessage().substring(0, Math.min(e.getMessage().length(), 1000)));
            job.setDurationMs(System.currentTimeMillis() - startMs);
            job.setUpdatedAt(Instant.now());
            jobRepo.save(job);
            throw new RuntimeException("Report generation failed: " + e.getMessage(), e);
        }
    }

    // ── Job lookup ────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public ReportJobDto getJob(String id) {
        return ReportJobDto.from(findJobOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<ReportJobDto> listJobs(Pageable pageable) {
        return jobRepo.findAll(pageable).map(ReportJobDto::from);
    }

    @Transactional(readOnly = true)
    public Page<ReportJobDto> listByStatus(ReportStatus status, Pageable pageable) {
        return jobRepo.findByStatus(status, pageable).map(ReportJobDto::from);
    }

    // ── Download ──────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public Resource download(String id) {
        ReportJob job = findJobOrThrow(id);
        if (job.getStatus() != ReportStatus.COMPLETED || job.getStoragePath() == null) {
            throw new IllegalStateException("Report job " + id + " is not ready for download (status=" + job.getStatus() + ")");
        }
        return storage.load(job.getStoragePath());
    }

    // ── Cancel ────────────────────────────────────────────────────────────
    @Transactional
    public ReportJobDto cancel(String id) {
        ReportJob job = findJobOrThrow(id);
        if (job.getStatus() == ReportStatus.COMPLETED || job.getStatus() == ReportStatus.FAILED) {
            throw new IllegalStateException("Cannot cancel job in status " + job.getStatus());
        }
        job.setStatus(ReportStatus.CANCELLED);
        job.setUpdatedAt(Instant.now());
        return ReportJobDto.from(jobRepo.save(job));
    }

    // ── Stats ─────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public ReportStatsDto getStats() {
        long totalJobs   = jobRepo.count();
        long pendingJobs = jobRepo.countByStatus(ReportStatus.QUEUED);
        long runningJobs = jobRepo.countByStatus(ReportStatus.RUNNING);
        long failedJobs  = jobRepo.countByStatus(ReportStatus.FAILED);

        Instant startOfToday = LocalDate.now().atStartOfDay().toInstant(ZoneOffset.UTC);
        long completedToday  = jobRepo.countSince(startOfToday);

        Map<String, Long> byStatus = toMap(jobRepo.countGroupedByStatus());
        Map<String, Long> byFormat = toMap(jobRepo.countGroupedByFormat());
        Map<String, Long> byType   = toMap(jobRepo.countGroupedByType());
        Double avg = jobRepo.avgDurationMs();

        return new ReportStatsDto(totalJobs, completedToday, pendingJobs, runningJobs, failedJobs,
                byStatus, byFormat, byType, avg == null ? 0.0 : avg);
    }

    // ── Helpers ───────────────────────────────────────────────────────────
    private ReportJob findJobOrThrow(String id) {
        return jobRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Report job not found: " + id));
    }

    private ReportJob buildJob(ReportRequest req) {
        ReportJob job = new ReportJob();
        job.setReportType(req.reportType());
        job.setFormat(req.format());
        job.setTitle(req.title());
        job.setRequestedBy(req.requestedBy());
        job.setCustomQuery(req.customQuery());
        return job;
    }

    private Map<String, Long> toMap(List<Object[]> rows) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            map.put(row[0] == null ? "UNKNOWN" : row[0].toString(), ((Number) row[1]).longValue());
        }
        return map;
    }
}
