package com.smsmaster.controller;

import com.smsmaster.domain.SmsStatus;
import com.smsmaster.dto.SmsStatsDto;
import com.smsmaster.dto.SmsStatusDto;
import com.smsmaster.service.SmsService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

/**
 * Audit / reporting controller.
 *
 * <pre>
 * GET /api/sms           – paginated list of all SMS records
 * GET /api/sms?status=   – filter by status
 * GET /api/sms/{id}      – single record details
 * GET /api/sms/stats     – aggregate stats
 * </pre>
 */
@RestController
@RequestMapping("/api/sms")
public class SmsAuditController {

    private final SmsService smsService;

    public SmsAuditController(SmsService smsService) {
        this.smsService = smsService;
    }

    @GetMapping
    public Page<SmsStatusDto> list(
        @RequestParam(required = false) SmsStatus status,
        @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return status != null
            ? smsService.listByStatus(status, pageable)
            : smsService.listAll(pageable);
    }

    @GetMapping("/{id}")
    public SmsStatusDto getById(@PathVariable String id) {
        return smsService.getStatus(id);
    }

    @GetMapping("/stats")
    public SmsStatsDto stats() {
        return smsService.getStats();
    }
}
