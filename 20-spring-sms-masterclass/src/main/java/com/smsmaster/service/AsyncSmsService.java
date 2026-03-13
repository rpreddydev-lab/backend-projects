package com.smsmaster.service;

import com.smsmaster.domain.SmsStatus;
import com.smsmaster.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Async wrappers around {@link SmsService}.
 *
 * <p>All methods run on the {@code smsTaskExecutor} thread pool and return
 * {@link CompletableFuture}, freeing the HTTP request thread immediately.
 */
@Service
public class AsyncSmsService {

    private static final Logger log = LoggerFactory.getLogger(AsyncSmsService.class);

    private final SmsService smsService;

    public AsyncSmsService(SmsService smsService) {
        this.smsService = smsService;
    }

    @Async("smsTaskExecutor")
    public CompletableFuture<SmsResponse> sendSmsAsync(SendSmsRequest req) {
        log.debug("Async: sending SMS to {}", req.to());
        return CompletableFuture.completedFuture(smsService.sendSms(req));
    }

    @Async("smsTaskExecutor")
    public CompletableFuture<List<SmsResponse>> sendBulkAsync(BulkSmsRequest req) {
        log.debug("Async: bulk sending {} messages", req.messages().size());
        return CompletableFuture.completedFuture(smsService.sendBulk(req));
    }

    @Async("smsTaskExecutor")
    public CompletableFuture<SmsResponse> sendOtpAsync(OtpRequest req) {
        log.debug("Async: sending OTP to {}", req.to());
        return CompletableFuture.completedFuture(smsService.sendOtp(req));
    }
}
