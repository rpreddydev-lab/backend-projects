package com.emailmaster.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Send the same email to many recipients (each gets their own message, not a group send).
 */
public record BulkEmailRequest(
    @NotEmpty @Size(max = 500) List<@Valid SimpleEmailRequest> emails
) {}
