package com.emailmaster.controller;

import com.emailmaster.domain.EmailStatus;
import com.emailmaster.dto.*;
import com.emailmaster.service.AsyncEmailService;
import com.emailmaster.service.EmailService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * REST controller for sending emails.
 *
 * <pre>
 * POST /api/emails/send                – plain-text or HTML (synchronous)
 * POST /api/emails/send-async          – async (queued, returns 202)
 * POST /api/emails/send-template       – Thymeleaf template
 * POST /api/emails/send-template-async – Thymeleaf template, async
 * POST /api/emails/send-bulk           – bulk send (up to 500)
 * POST /api/emails/send-attachment     – multipart with file
 * GET  /api/emails/{id}/status         – poll send status
 * POST /api/emails/{id}/retry          – manually retry a FAILED email
 * </pre>
 */
@RestController
@RequestMapping("/api/emails")
public class EmailController {

    private final EmailService emailService;
    private final AsyncEmailService asyncEmailService;

    public EmailController(EmailService emailService, AsyncEmailService asyncEmailService) {
        this.emailService = emailService;
        this.asyncEmailService = asyncEmailService;
    }

    // ── Synchronous send ────────────────────────────────────────────────────

    @PostMapping("/send")
    @ResponseStatus(HttpStatus.CREATED)
    public EmailResponse send(@Valid @RequestBody SimpleEmailRequest req) {
        return emailService.sendSimple(req);
    }

    // ── Async send ──────────────────────────────────────────────────────────

    @PostMapping("/send-async")
    public ResponseEntity<EmailResponse> sendAsync(@Valid @RequestBody SimpleEmailRequest req) {
        CompletableFuture<EmailResponse> future = asyncEmailService.sendSimpleAsync(req);
        // Return 202 Accepted immediately; client can poll /{id}/status
        EmailResponse placeholder = EmailResponse.accepted(
            "queued", req.to(), req.subject(), req.emailType(), req.correlationId());
        return ResponseEntity.accepted().body(placeholder);
    }

    // ── Template send ───────────────────────────────────────────────────────

    @PostMapping("/send-template")
    @ResponseStatus(HttpStatus.CREATED)
    public EmailResponse sendTemplate(@Valid @RequestBody TemplateEmailRequest req) {
        return emailService.sendTemplate(req);
    }

    @PostMapping("/send-template-async")
    public ResponseEntity<EmailResponse> sendTemplateAsync(
        @Valid @RequestBody TemplateEmailRequest req) {
        asyncEmailService.sendTemplateAsync(req);
        EmailResponse placeholder = EmailResponse.accepted(
            "queued", req.to(), req.subject(), null, req.correlationId());
        return ResponseEntity.accepted().body(placeholder);
    }

    // ── Bulk send ───────────────────────────────────────────────────────────

    @PostMapping("/send-bulk")
    @ResponseStatus(HttpStatus.CREATED)
    public List<EmailResponse> sendBulk(@Valid @RequestBody BulkEmailRequest req) {
        return emailService.sendBulk(req);
    }

    @PostMapping("/send-bulk-async")
    public ResponseEntity<String> sendBulkAsync(@Valid @RequestBody BulkEmailRequest req) {
        asyncEmailService.sendBulkAsync(req);
        return ResponseEntity.accepted().body("Bulk job queued for " + req.emails().size() + " recipients");
    }

    // ── Attachment send ─────────────────────────────────────────────────────

    /**
     * Send an email with one or more file attachments via multipart/form-data.
     *
     * <p>Form fields: {@code to}, {@code subject}, {@code body} (HTML), {@code correlationId}
     * (optional), plus one or more {@code files} parts.
     */
    @PostMapping("/send-attachment")
    @ResponseStatus(HttpStatus.CREATED)
    public EmailResponse sendAttachment(
        @RequestParam String to,
        @RequestParam String subject,
        @RequestParam(defaultValue = "<p>Please find the attachment(s).</p>") String body,
        @RequestParam(required = false) String correlationId,
        @RequestParam("files") List<MultipartFile> files) throws IOException {

        Map<String, byte[]> attachments = new java.util.LinkedHashMap<>();
        for (MultipartFile f : files) {
            attachments.put(
                f.getOriginalFilename() != null ? f.getOriginalFilename() : "attachment",
                f.getBytes());
        }
        return emailService.sendWithAttachments(to, subject, body, null, null,
                                                 null, correlationId, attachments);
    }

    // ── Status & retry ──────────────────────────────────────────────────────

    @GetMapping("/{id}/status")
    public EmailStatusDto getStatus(@PathVariable String id) {
        return emailService.getStatus(id);
    }

    @PostMapping("/{id}/retry")
    public EmailResponse retry(@PathVariable String id) {
        return emailService.retryFailed(id);
    }
}
