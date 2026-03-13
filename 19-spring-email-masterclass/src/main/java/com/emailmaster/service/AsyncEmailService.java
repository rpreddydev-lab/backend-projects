package com.emailmaster.service;

import com.emailmaster.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Async wrappers around {@link EmailService}.
 *
 * <p>All methods return {@link CompletableFuture} and are executed on the
 * {@code emailTaskExecutor} thread pool, keeping the HTTP response thread free.
 */
@Service
public class AsyncEmailService {

    private static final Logger log = LoggerFactory.getLogger(AsyncEmailService.class);

    private final EmailService emailService;

    public AsyncEmailService(EmailService emailService) {
        this.emailService = emailService;
    }

    @Async("emailTaskExecutor")
    public CompletableFuture<EmailResponse> sendSimpleAsync(SimpleEmailRequest req) {
        log.debug("Async: sending simple email to {}", req.to());
        return CompletableFuture.completedFuture(emailService.sendSimple(req));
    }

    @Async("emailTaskExecutor")
    public CompletableFuture<EmailResponse> sendTemplateAsync(TemplateEmailRequest req) {
        log.debug("Async: sending template '{}' to {}", req.templateName(), req.to());
        return CompletableFuture.completedFuture(emailService.sendTemplate(req));
    }

    @Async("emailTaskExecutor")
    public CompletableFuture<List<EmailResponse>> sendBulkAsync(BulkEmailRequest req) {
        log.debug("Async: bulk send of {} emails", req.emails().size());
        return CompletableFuture.completedFuture(emailService.sendBulk(req));
    }

    @Async("emailTaskExecutor")
    public CompletableFuture<EmailResponse> sendWithAttachmentsAsync(
        String to, String subject, String htmlBody,
        List<String> cc, List<String> bcc, String replyTo,
        String correlationId, Map<String, byte[]> attachments) {
        log.debug("Async: sending attachment email to {}", to);
        return CompletableFuture.completedFuture(
            emailService.sendWithAttachments(to, subject, htmlBody, cc, bcc,
                                              replyTo, correlationId, attachments));
    }
}
