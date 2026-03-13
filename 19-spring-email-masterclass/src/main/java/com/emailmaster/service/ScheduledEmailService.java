package com.emailmaster.service;

import com.emailmaster.domain.EmailRecord;
import com.emailmaster.domain.EmailStatus;
import com.emailmaster.repository.EmailRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Background scheduler that retries FAILED emails and marks stale ones as PERMANENTLY_FAILED.
 */
@Service
public class ScheduledEmailService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledEmailService.class);

    private final EmailRecordRepository repository;
    private final EmailService emailService;

    public ScheduledEmailService(EmailRecordRepository repository, EmailService emailService) {
        this.repository = repository;
        this.emailService = emailService;
    }

    /**
     * Retry all FAILED emails that still have remaining attempts — runs every 5 minutes.
     */
    @Scheduled(fixedDelayString = "${app.email.retry-delay-minutes:5}000", initialDelay = 60000)
    @Transactional
    public void retryFailedEmails() {
        List<EmailRecord> retryable = repository.findRetryable();
        if (retryable.isEmpty()) {
            log.debug("No retryable emails found");
            return;
        }
        log.info("Retrying {} failed email(s)", retryable.size());
        for (EmailRecord record : retryable) {
            try {
                emailService.retryFailed(record.getId());
            } catch (Exception ex) {
                log.warn("Retry failed for email {}: {}", record.getId(), ex.getMessage());
            }
        }
    }

    /**
     * Mark emails stuck in SENDING for more than 10 minutes as FAILED — runs every 15 minutes.
     */
    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public void markStaleSendingAsFailed() {
        Instant staleThreshold = Instant.now().minusSeconds(600);
        repository.findAll().stream()
            .filter(r -> r.getStatus() == EmailStatus.SENDING
                      && r.getLastAttemptedAt() != null
                      && r.getLastAttemptedAt().isBefore(staleThreshold))
            .forEach(r -> {
                log.warn("Marking stale SENDING email {} as FAILED", r.getId());
                r.setStatus(EmailStatus.FAILED);
                r.setFailureReason("Stale: no completion after 10 minutes");
                repository.save(r);
            });
    }

    /**
     * Exhausted-attempts cleanup — runs daily at 03:00.
     */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void markExhaustedAsPermanentlyFailed() {
        List<EmailRecord> stale = repository.findStaleFailed(
            Instant.now().minusSeconds(24 * 3600));
        stale.stream()
            .filter(r -> r.getAttempts() >= r.getMaxAttempts())
            .forEach(r -> {
                r.setStatus(EmailStatus.PERMANENTLY_FAILED);
                repository.save(r);
                log.info("Email {} permanently failed after {} attempts", r.getId(), r.getAttempts());
            });
    }
}
