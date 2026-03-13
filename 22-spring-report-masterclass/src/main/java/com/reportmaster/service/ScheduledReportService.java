package com.reportmaster.service;

import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.repository.ReportJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ScheduledReportService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledReportService.class);
    private static final long STALE_THRESHOLD_MINUTES = 30;

    private final ReportJobRepository jobRepo;
    private final ReportStorageService storage;

    public ScheduledReportService(ReportJobRepository jobRepo, ReportStorageService storage) {
        this.jobRepo = jobRepo;
        this.storage = storage;
    }

    /**
     * Every hour: delete files for expired COMPLETED jobs and mark them EXPIRED.
     */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void purgeExpiredReports() {
        List<ReportJob> expired = jobRepo.findExpired(Instant.now());
        if (expired.isEmpty()) {
            log.debug("No expired reports to purge");
            return;
        }
        log.info("Purging {} expired report(s)", expired.size());
        for (ReportJob job : expired) {
            storage.delete(job.getStoragePath());
            job.setStatus(ReportStatus.EXPIRED);
            job.setStoragePath(null);
            job.setUpdatedAt(Instant.now());
        }
        jobRepo.saveAll(expired);
    }

    /**
     * Every 5 minutes: mark RUNNING jobs that have been running too long as FAILED.
     */
    @Scheduled(cron = "0 */5 * * * *")
    @Transactional
    public void markStaleJobsFailed() {
        Instant threshold = Instant.now().minusSeconds(STALE_THRESHOLD_MINUTES * 60);
        List<ReportJob> stale = jobRepo.findStaleRunning(threshold);
        if (stale.isEmpty()) {
            log.debug("No stale running jobs found");
            return;
        }
        log.warn("Marking {} stale RUNNING job(s) as FAILED", stale.size());
        for (ReportJob job : stale) {
            job.setStatus(ReportStatus.FAILED);
            job.setErrorMessage("Job timed out after " + STALE_THRESHOLD_MINUTES + " minutes");
            job.setUpdatedAt(Instant.now());
        }
        jobRepo.saveAll(stale);
    }
}
