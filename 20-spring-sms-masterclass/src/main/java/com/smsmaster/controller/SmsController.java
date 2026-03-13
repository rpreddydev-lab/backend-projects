package com.smsmaster.controller;

import com.smsmaster.domain.SmsStatus;
import com.smsmaster.dto.*;
import com.smsmaster.service.AsyncSmsService;
import com.smsmaster.service.SmsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * REST controller for sending SMS messages.
 *
 * <pre>
 * POST /api/sms/send              – single SMS (synchronous)
 * POST /api/sms/send-async        – single SMS (async, 202)
 * POST /api/sms/send-bulk         – bulk up to 500 (synchronous)
 * POST /api/sms/send-bulk-async   – bulk (async, 202)
 * POST /api/sms/otp/send          – generate &amp; send OTP
 * POST /api/sms/otp/verify        – verify OTP code
 * GET  /api/sms/{id}/status       – poll status
 * POST /api/sms/{id}/retry        – manually retry a FAILED SMS
 * </pre>
 */
@RestController
@RequestMapping("/api/sms")
public class SmsController {

    private final SmsService smsService;
    private final AsyncSmsService asyncSmsService;

    public SmsController(SmsService smsService, AsyncSmsService asyncSmsService) {
        this.smsService = smsService;
        this.asyncSmsService = asyncSmsService;
    }

    // ── Single send ─────────────────────────────────────────────────────────

    @PostMapping("/send")
    @ResponseStatus(HttpStatus.CREATED)
    public SmsResponse send(@Valid @RequestBody SendSmsRequest req) {
        return smsService.sendSms(req);
    }

    @PostMapping("/send-async")
    public ResponseEntity<SmsResponse> sendAsync(@Valid @RequestBody SendSmsRequest req) {
        asyncSmsService.sendSmsAsync(req);
        return ResponseEntity.accepted().body(
            SmsResponse.accepted("queued", req.to(), req.body(),
                                  req.smsType(), null, req.correlationId()));
    }

    // ── Bulk send ───────────────────────────────────────────────────────────

    @PostMapping("/send-bulk")
    @ResponseStatus(HttpStatus.CREATED)
    public List<SmsResponse> sendBulk(@Valid @RequestBody BulkSmsRequest req) {
        return smsService.sendBulk(req);
    }

    @PostMapping("/send-bulk-async")
    public ResponseEntity<String> sendBulkAsync(@Valid @RequestBody BulkSmsRequest req) {
        asyncSmsService.sendBulkAsync(req);
        return ResponseEntity.accepted()
            .body("Bulk job queued for " + req.messages().size() + " recipients");
    }

    // ── OTP ─────────────────────────────────────────────────────────────────

    @PostMapping("/otp/send")
    @ResponseStatus(HttpStatus.CREATED)
    public SmsResponse sendOtp(@Valid @RequestBody OtpRequest req) {
        return smsService.sendOtp(req);
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<OtpVerifyResponse> verifyOtp(@Valid @RequestBody OtpVerifyRequest req) {
        boolean valid = smsService.verifyOtp(req);
        return ResponseEntity.ok(new OtpVerifyResponse(valid,
            valid ? "Code verified successfully" : "Invalid or expired code"));
    }

    // ── Status & retry ──────────────────────────────────────────────────────

    @GetMapping("/{id}/status")
    public SmsStatusDto getStatus(@PathVariable String id) {
        return smsService.getStatus(id);
    }

    @PostMapping("/{id}/retry")
    public SmsResponse retry(@PathVariable String id) {
        return smsService.retryFailed(id);
    }
}
