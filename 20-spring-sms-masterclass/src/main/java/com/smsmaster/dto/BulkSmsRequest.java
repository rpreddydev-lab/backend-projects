package com.smsmaster.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request to send the same message to multiple recipients (max 500).
 */
public record BulkSmsRequest(
    @NotEmpty @Size(max = 500)
    List<@Valid SendSmsRequest> messages
) {}
