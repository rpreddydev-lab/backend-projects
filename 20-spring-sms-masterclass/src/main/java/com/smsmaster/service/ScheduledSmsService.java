package com.smsmaster.service;

import com.smsmaster.domain.SmsRecord;
import com.smsmaster.domain.SmsStatus;
import com.smsmaster.repository.SmsRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Background scheduler:
 * <ul>
 *   <li>Retries FAILED SMS every 5 minutes</li>
 *   <li>Marks stale SENDING records as FAILED every 15 minutes</li>
 *   <li>Marks exhausted-attempt records as PERMANENTLY_FAILED daily at 03:00</li>
 * </ul>
 */
@Service
public class ScheduledSmsService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledSmsService.class);

    private final SmsRecordRepository repository;
    private final SmsService smsService;

    public ScheduledSmsService(SmsRecordRepository repository, SmsService smsService) {
        this.repository = repository;
        this.smsService = smsService;
    }

    @Scheduled(fixedDelayString = "${app.sms.retry-delay-minutes:5}000", initialDelay = 60_000)
    @Transactional
    public void retryFailedSms() {
        List<SmsRecord> retryable = repository.findRetryable();
        if (retryable.isEmpty()) {
            log.debug("No retryable SMS records found");
            return;
        }
        log.info("Retrying {} failed SMS record(s)", retryable.size());
        for (SmsRecord record : retryable) {
            try {
                smsService.retryFailed(record.getId());
            } catch (Exception ex) {
                log.warn("Retry failed for SMS {}: {}", record.getId(), ex.getMessage());
            }
        }
    }

    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public void markStaleSendingAsFailed() {
        Instant threshold = Instant.now().minusSeconds(600);
        repository.findAll().stream()
            .filter(r -> r.getStatus() == SmsStatus.SENDING
                      && r.getLastAttemptedAt() != null
                      && r.getLastAttemptedAt().isBefore(threshold))
            .forEach(r -> {
                log.warn("Marking stale SENDING SMS {} as FAILED", r.getId());
                r.setStatus(SmsStatus.FAILED);
                r.setFailureReason("Stale: no completion after 10 minutes");
                repository.save(r);
            });
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void markExhaustedAsPermanentlyFailed() {
        repository.findStaleFailed(Instant.now().minusSeconds(24 * 3600)).stream()
            .filter(r -> r.getAttempts() >= r.getMaxAttempts())
            .forEach(r -> {
                r.setStatus(SmsStatus.PERMANENTLY_FAILED);
                repository.save(r);
                log.info("SMS {} permanently failed after {} attempts",
                         r.getId(), r.getAttempts());
            });
    }
}
