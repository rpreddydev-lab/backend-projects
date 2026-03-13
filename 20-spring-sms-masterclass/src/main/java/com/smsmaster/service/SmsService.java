package com.smsmaster.service;

import com.smsmaster.config.SmsProperties;
import com.smsmaster.domain.SmsRecord;
import com.smsmaster.domain.SmsStatus;
import com.smsmaster.domain.SmsType;
import com.smsmaster.dto.*;
import com.smsmaster.exception.SmsNotFoundException;
import com.smsmaster.exception.SmsSendException;
import com.smsmaster.provider.SmsSenderProvider;
import com.smsmaster.provider.SmsSendProviderException;
import com.smsmaster.repository.SmsRecordRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Core SMS service — synchronous send with audit, retry, OTP, and metrics.
 *
 * <p>Covers:
 * <ul>
 *   <li>Plain transactional SMS</li>
 *   <li>OTP generation &amp; verification</li>
 *   <li>Bulk send</li>
 *   <li>Provider-level retry ({@link @Retryable})</li>
 *   <li>Persistent audit log via {@link SmsRecord}</li>
 *   <li>Micrometer metrics (sent counter, failure counter, send timer)</li>
 * </ul>
 */
@Service
@Transactional
public class SmsService {

    private static final Logger log = LoggerFactory.getLogger(SmsService.class);
    private static final SecureRandom RNG = new SecureRandom();

    private final SmsSenderProvider provider;
    private final SmsRecordRepository repository;
    private final SmsProperties props;
    private final Counter sentCounter;
    private final Counter failureCounter;
    private final Timer sendTimer;

    public SmsService(SmsSenderProvider provider,
                      SmsRecordRepository repository,
                      SmsProperties props,
                      MeterRegistry meterRegistry) {
        this.provider   = provider;
        this.repository = repository;
        this.props      = props;
        this.sentCounter   = Counter.builder("sms.sent.total")
            .description("Total SMS sent successfully").register(meterRegistry);
        this.failureCounter = Counter.builder("sms.failures.total")
            .description("Total SMS send failures").register(meterRegistry);
        this.sendTimer = Timer.builder("sms.send.duration")
            .description("Time to send an SMS").register(meterRegistry);
    }

    // ── Single transactional SMS ────────────────────────────────────────────

    @Retryable(retryFor = SmsSendProviderException.class,
               maxAttempts = 3, backoff = @Backoff(delay = 1000, multiplier = 2))
    public SmsResponse sendSms(SendSmsRequest req) {
        SmsRecord record = initRecord(req.to(), req.from(), req.body(),
                                       req.smsType(), req.correlationId());
        return doSend(record, req.from());
    }

    // ── Bulk SMS ────────────────────────────────────────────────────────────

    public List<SmsResponse> sendBulk(BulkSmsRequest req) {
        return req.messages().stream()
            .map(this::sendSms)
            .collect(Collectors.toList());
    }

    // ── OTP ─────────────────────────────────────────────────────────────────

    /**
     * Generate a numeric OTP, persist it, and send it to the phone.
     */
    public SmsResponse sendOtp(OtpRequest req) {
        String code = generateOtpCode(props.getOtpLength());
        String body = "Your verification code is: " + code
                    + ". Expires in " + props.getOtpExpiryMinutes() + " minutes.";

        SmsRecord record = initRecord(req.to(), null, body, SmsType.OTP, req.correlationId());
        record.setOtpCode(code);
        record.setOtpExpiresAt(Instant.now().plusSeconds(props.getOtpExpiryMinutes() * 60L));
        repository.save(record);

        return doSend(record, null);
    }

    /**
     * Verify an OTP code.
     *
     * @return {@code true} if valid and not expired; {@code false} otherwise
     */
    @Transactional
    public boolean verifyOtp(OtpVerifyRequest req) {
        List<SmsRecord> active = repository.findActiveOtp(req.to(), Instant.now());
        for (SmsRecord r : active) {
            if (req.code().equals(r.getOtpCode())) {
                // Invalidate the OTP so it can't be reused
                r.setStatus(SmsStatus.DELIVERED);
                repository.save(r);
                return true;
            }
        }
        return false;
    }

    // ── Retry a specific failed SMS ─────────────────────────────────────────

    public SmsResponse retryFailed(String smsId) {
        SmsRecord record = repository.findById(smsId)
            .orElseThrow(() -> new SmsNotFoundException(smsId));
        if (record.getStatus() != SmsStatus.FAILED) {
            throw new IllegalStateException("SMS " + smsId + " is not in FAILED state");
        }
        record.setStatus(SmsStatus.PENDING);
        repository.save(record);
        return doSend(record, record.getFromNumber());
    }

    // ── Query ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public SmsStatusDto getStatus(String smsId) {
        SmsRecord r = repository.findById(smsId)
            .orElseThrow(() -> new SmsNotFoundException(smsId));
        return toStatusDto(r);
    }

    @Transactional(readOnly = true)
    public Page<SmsStatusDto> listAll(Pageable pageable) {
        return repository.findAll(pageable).map(this::toStatusDto);
    }

    @Transactional(readOnly = true)
    public Page<SmsStatusDto> listByStatus(SmsStatus status, Pageable pageable) {
        return repository.findByStatus(status, pageable).map(this::toStatusDto);
    }

    @Transactional(readOnly = true)
    public SmsStatsDto getStats() {
        long total       = repository.count();
        long sent        = repository.countByStatus(SmsStatus.SENT);
        long delivered   = repository.countByStatus(SmsStatus.DELIVERED);
        long failed      = repository.countByStatus(SmsStatus.FAILED);
        long pending     = repository.countByStatus(SmsStatus.PENDING);
        long permFailed  = repository.countByStatus(SmsStatus.PERMANENTLY_FAILED);
        long last24h     = repository.countSince(Instant.now().minusSeconds(86400));

        Map<String, Long> byStatus = repository.countGroupedByStatus().stream()
            .collect(Collectors.toMap(r -> r[0].toString(), r -> (Long) r[1]));
        Map<String, Long> byProvider = repository.countGroupedByProvider().stream()
            .collect(Collectors.toMap(r -> r[0].toString(), r -> (Long) r[1]));

        return new SmsStatsDto(total, sent, delivered, failed, pending,
                                permFailed, last24h, byStatus, byProvider);
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private SmsResponse doSend(SmsRecord record, String fromOverride) {
        record.setStatus(SmsStatus.SENDING);
        record.setAttempts(record.getAttempts() + 1);
        record.setLastAttemptedAt(Instant.now());
        repository.save(record);

        Timer.Sample sample = Timer.start();
        try {
            String msgId = provider.send(record.getToNumber(), fromOverride, record.getBody());
            record.setStatus(SmsStatus.SENT);
            record.setSentAt(Instant.now());
            record.setProviderMessageId(msgId);
            repository.save(record);
            sample.stop(sendTimer);
            sentCounter.increment();
            log.info("SMS sent: id={} to={} provider={} msgId={}",
                     record.getId(), record.getToNumber(), provider.providerName(), msgId);
            return SmsResponse.sent(record.getId(), record.getToNumber(), record.getBody(),
                                     record.getSmsType(), provider.providerName(),
                                     msgId, record.getCorrelationId());
        } catch (SmsSendProviderException ex) {
            failureCounter.increment();
            boolean exhausted = record.getAttempts() >= record.getMaxAttempts();
            record.setStatus(exhausted ? SmsStatus.PERMANENTLY_FAILED : SmsStatus.FAILED);
            record.setFailureReason(ex.getMessage());
            repository.save(record);
            log.error("SMS failed: id={} to={} attempt={}/{} reason={}",
                      record.getId(), record.getToNumber(),
                      record.getAttempts(), record.getMaxAttempts(), ex.getMessage());
            throw new SmsSendException("Failed to send SMS to " + record.getToNumber(), ex);
        }
    }

    private SmsRecord initRecord(String to, String from, String body,
                                  SmsType type, String correlationId) {
        SmsRecord r = new SmsRecord();
        r.setToNumber(to);
        r.setFromNumber(from);
        r.setBody(body);
        r.setSmsType(type);
        r.setCorrelationId(correlationId);
        r.setProvider(provider.providerName());
        r.setMaxAttempts(props.getMaxRetryAttempts());
        return repository.save(r);
    }

    private String generateOtpCode(int length) {
        int bound = (int) Math.pow(10, length);
        int lower = bound / 10;
        return String.valueOf(lower + RNG.nextInt(bound - lower));
    }

    SmsStatusDto toStatusDto(SmsRecord r) {
        return new SmsStatusDto(
            r.getId(), r.getToNumber(), r.getFromNumber(), r.getBody(),
            r.getSmsType(), r.getStatus(), r.getProvider(),
            r.getProviderMessageId(), r.getAttempts(), r.getMaxAttempts(),
            r.getLastAttemptedAt(), r.getSentAt(), r.getDeliveredAt(),
            r.getFailureReason(), r.getCorrelationId(),
            r.getCreatedAt(), r.getUpdatedAt()
        );
    }
}
