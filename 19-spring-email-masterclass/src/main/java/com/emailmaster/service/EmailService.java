package com.emailmaster.service;

import com.emailmaster.config.EmailProperties;
import com.emailmaster.domain.EmailRecord;
import com.emailmaster.domain.EmailStatus;
import com.emailmaster.domain.EmailType;
import com.emailmaster.dto.*;
import com.emailmaster.exception.EmailNotFoundException;
import com.emailmaster.repository.EmailRecordRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Core email service — synchronous send with audit, retry, and metrics.
 *
 * <p>All public send methods:
 * <ol>
 *   <li>Persist an {@link EmailRecord} (status=PENDING)</li>
 *   <li>Build the MimeMessage via {@link EmailBuilder}</li>
 *   <li>Send via {@link JavaMailSender}</li>
 *   <li>Update the record to SENT or FAILED</li>
 * </ol>
 *
 * <p>{@link @Retryable} backs off on {@link org.springframework.mail.MailException}
 * so transient SMTP errors are retried automatically up to 3 times.
 */
@Service
@Transactional
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final EmailBuilder builder;
    private final EmailTemplateService templateService;
    private final EmailRecordRepository repository;
    private final EmailProperties props;
    private final Counter sentCounter;
    private final Counter failureCounter;
    private final Timer sendTimer;

    public EmailService(JavaMailSender mailSender,
                        EmailBuilder builder,
                        EmailTemplateService templateService,
                        EmailRecordRepository repository,
                        EmailProperties props,
                        MeterRegistry meterRegistry) {
        this.mailSender = mailSender;
        this.builder = builder;
        this.templateService = templateService;
        this.repository = repository;
        this.props = props;
        this.sentCounter = Counter.builder("email.sent.total")
            .description("Total emails sent successfully").register(meterRegistry);
        this.failureCounter = Counter.builder("email.failures.total")
            .description("Total email send failures").register(meterRegistry);
        this.sendTimer = Timer.builder("email.send.duration")
            .description("Time to send an email").register(meterRegistry);
    }

    // ── Simple plain-text / HTML ────────────────────────────────────────────

    @Retryable(retryFor = org.springframework.mail.MailException.class,
               maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
    public EmailResponse sendSimple(SimpleEmailRequest req) {
        EmailRecord record = initRecord(req.to(), req.subject(), req.emailType(),
            req.correlationId(), req.cc(), req.bcc(), false);
        return sendAndUpdate(record, () -> req.html()
            ? builder.buildHtml(req.to(), req.subject(), req.body(),
                                 req.cc(), req.bcc(), req.replyTo())
            : builder.buildPlainText(req.to(), req.subject(), req.body(),
                                      req.cc(), req.bcc(), req.replyTo()));
    }

    // ── Template email ──────────────────────────────────────────────────────

    @Retryable(retryFor = org.springframework.mail.MailException.class,
               maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
    public EmailResponse sendTemplate(TemplateEmailRequest req) {
        EmailType type = resolveTemplateType(req.templateName());
        EmailRecord record = initRecord(req.to(), req.subject(), type,
            req.correlationId(), req.cc(), req.bcc(), false);
        record.setTemplateName(req.templateName());
        repository.save(record);
        return sendAndUpdate(record, () -> {
            String html = templateService.render(req.templateName(), req.variables());
            return builder.buildHtml(req.to(), req.subject(), html,
                                      req.cc(), req.bcc(), req.replyTo());
        });
    }

    // ── Attachment email ────────────────────────────────────────────────────

    @Retryable(retryFor = org.springframework.mail.MailException.class,
               maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
    public EmailResponse sendWithAttachments(String to, String subject, String htmlBody,
                                              List<String> cc, List<String> bcc,
                                              String replyTo, String correlationId,
                                              Map<String, byte[]> attachments) {
        EmailRecord record = initRecord(to, subject, EmailType.ATTACHMENT,
            correlationId, cc, bcc, true);
        return sendAndUpdate(record, () ->
            builder.buildWithAttachments(to, subject, htmlBody, cc, bcc, replyTo, attachments));
    }

    // ── Bulk ────────────────────────────────────────────────────────────────

    public List<EmailResponse> sendBulk(BulkEmailRequest req) {
        return req.emails().stream()
            .map(this::sendSimple)
            .collect(Collectors.toList());
    }

    // ── Retry a specific failed email ───────────────────────────────────────

    public EmailResponse retryFailed(String emailId) {
        EmailRecord record = repository.findById(emailId)
            .orElseThrow(() -> new EmailNotFoundException(emailId));
        if (record.getStatus() != EmailStatus.FAILED) {
            throw new IllegalStateException("Email " + emailId + " is not in FAILED state");
        }
        record.setStatus(EmailStatus.PENDING);
        repository.save(record);
        // Re-send using stored recipient/subject/preview
        return sendAndUpdate(record, () -> builder.buildPlainText(
            record.getRecipient(), record.getSubject(),
            record.getBodyPreview() != null ? record.getBodyPreview() : "(no body stored)"));
    }

    // ── Query methods ───────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public EmailStatusDto getStatus(String emailId) {
        EmailRecord r = repository.findById(emailId)
            .orElseThrow(() -> new EmailNotFoundException(emailId));
        return toStatusDto(r);
    }

    @Transactional(readOnly = true)
    public Page<EmailStatusDto> listAll(Pageable pageable) {
        return repository.findAll(pageable).map(this::toStatusDto);
    }

    @Transactional(readOnly = true)
    public Page<EmailStatusDto> listByStatus(EmailStatus status, Pageable pageable) {
        return repository.findByStatus(status, pageable).map(this::toStatusDto);
    }

    @Transactional(readOnly = true)
    public EmailStatsDto getStats() {
        long total = repository.count();
        long sent = repository.countByStatus(EmailStatus.SENT);
        long failed = repository.countByStatus(EmailStatus.FAILED);
        long pending = repository.countByStatus(EmailStatus.PENDING);
        long permFailed = repository.countByStatus(EmailStatus.PERMANENTLY_FAILED);
        long last24h = repository.countSince(Instant.now().minusSeconds(86400));
        List<Object[]> grouped = repository.countGroupedByStatus();
        Map<String, Long> byStatus = grouped.stream()
            .collect(Collectors.toMap(r -> r[0].toString(), r -> (Long) r[1]));
        return new EmailStatsDto(total, sent, failed, pending, permFailed, last24h, byStatus);
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private EmailResponse sendAndUpdate(EmailRecord record, MessageSupplier supplier) {
        record.setStatus(EmailStatus.SENDING);
        record.setAttempts(record.getAttempts() + 1);
        record.setLastAttemptedAt(Instant.now());
        repository.save(record);

        Timer.Sample sample = Timer.start();
        try {
            MimeMessage message = supplier.build();
            mailSender.send(message);
            record.setStatus(EmailStatus.SENT);
            record.setSentAt(Instant.now());
            repository.save(record);
            sample.stop(sendTimer);
            sentCounter.increment();
            log.info("Email sent: id={} to={} subject={}", record.getId(),
                     record.getRecipient(), record.getSubject());
            return EmailResponse.sent(record.getId(), record.getRecipient(),
                                       record.getSubject(), record.getEmailType(),
                                       record.getCorrelationId());
        } catch (Exception ex) {
            failureCounter.increment();
            boolean exhausted = record.getAttempts() >= record.getMaxAttempts();
            record.setStatus(exhausted ? EmailStatus.PERMANENTLY_FAILED : EmailStatus.FAILED);
            record.setFailureReason(ex.getMessage());
            repository.save(record);
            log.error("Email failed: id={} to={} attempt={}/{} reason={}",
                      record.getId(), record.getRecipient(),
                      record.getAttempts(), record.getMaxAttempts(), ex.getMessage());
            throw new com.emailmaster.exception.EmailSendException(
                "Failed to send email to " + record.getRecipient(), ex);
        }
    }

    private EmailRecord initRecord(String to, String subject, EmailType type,
                                    String correlationId, List<String> cc,
                                    List<String> bcc, boolean hasAttachments) {
        EmailRecord record = new EmailRecord();
        record.setRecipient(to);
        record.setSubject(subject);
        record.setEmailType(type);
        record.setCorrelationId(correlationId);
        record.setHasAttachments(hasAttachments);
        record.setMaxAttempts(props.getMaxRetryAttempts());
        if (cc != null && !cc.isEmpty()) record.setCcList(String.join(",", cc));
        if (bcc != null && !bcc.isEmpty()) record.setBccList(String.join(",", bcc));
        return repository.save(record);
    }

    private EmailType resolveTemplateType(String templateName) {
        return switch (templateName.toLowerCase()) {
            case "welcome"            -> EmailType.TEMPLATE_WELCOME;
            case "password-reset"     -> EmailType.TEMPLATE_PASSWORD_RESET;
            case "order-confirmation" -> EmailType.TEMPLATE_ORDER_CONFIRMATION;
            default                   -> EmailType.TEMPLATE_NOTIFICATION;
        };
    }

    EmailStatusDto toStatusDto(EmailRecord r) {
        return new EmailStatusDto(r.getId(), r.getRecipient(), r.getCcList(),
            r.getSubject(), r.getEmailType(), r.getStatus(),
            r.getAttempts(), r.getMaxAttempts(), r.getLastAttemptedAt(),
            r.getSentAt(), r.getFailureReason(), r.getTemplateName(),
            r.getCorrelationId(), r.isHasAttachments(), r.getCreatedAt(), r.getUpdatedAt());
    }

    @FunctionalInterface
    interface MessageSupplier {
        MimeMessage build() throws Exception;
    }
}
