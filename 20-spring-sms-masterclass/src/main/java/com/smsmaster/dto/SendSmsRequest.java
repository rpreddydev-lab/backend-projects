package com.smsmaster.dto;

import com.smsmaster.domain.SmsType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request to send a single SMS message.
 *
 * @param to            E.164 destination number, e.g. {@code +14155552671}
 * @param from          Optional override sender number (null = use default from config)
 * @param body          Message text (max 1600 chars / 10 SMS segments)
 * @param smsType       Classification (defaults to TRANSACTIONAL)
 * @param correlationId Optional business key for idempotency / tracking
 */
public record SendSmsRequest(
    @NotBlank @Pattern(regexp = "^\\+[1-9]\\d{6,14}$", message = "must be E.164 format, e.g. +14155552671")
    String to,

    @Pattern(regexp = "^(\\+[1-9]\\d{6,14})?$", message = "must be E.164 format or empty")
    String from,

    @NotBlank @Size(max = 1600)
    String body,

    SmsType smsType,

    @Size(max = 100)
    String correlationId
) {
    public SendSmsRequest {
        if (smsType == null) smsType = SmsType.TRANSACTIONAL;
    }
}
