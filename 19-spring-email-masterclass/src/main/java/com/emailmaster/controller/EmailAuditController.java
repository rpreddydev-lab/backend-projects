package com.emailmaster.controller;

import com.emailmaster.domain.EmailStatus;
import com.emailmaster.dto.EmailStatsDto;
import com.emailmaster.dto.EmailStatusDto;
import com.emailmaster.service.EmailService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

/**
 * Audit / reporting controller.
 *
 * <pre>
 * GET /api/emails            – paginated list of all sent emails
 * GET /api/emails?status=    – filter by status
 * GET /api/emails/{id}       – single email details
 * GET /api/emails/stats      – aggregate stats
 * </pre>
 */
@RestController
@RequestMapping("/api/emails")
public class EmailAuditController {

    private final EmailService emailService;

    public EmailAuditController(EmailService emailService) {
        this.emailService = emailService;
    }

    @GetMapping
    public Page<EmailStatusDto> list(
        @RequestParam(required = false) EmailStatus status,
        @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        if (status != null) {
            return emailService.listByStatus(status, pageable);
        }
        return emailService.listAll(pageable);
    }

    @GetMapping("/{id}")
    public EmailStatusDto getById(@PathVariable String id) {
        return emailService.getStatus(id);
    }

    @GetMapping("/stats")
    public EmailStatsDto stats() {
        return emailService.getStats();
    }
}
