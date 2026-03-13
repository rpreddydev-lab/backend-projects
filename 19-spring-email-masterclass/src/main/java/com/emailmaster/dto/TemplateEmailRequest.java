package com.emailmaster.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * Request to render and send a Thymeleaf template email.
 */
public record TemplateEmailRequest(
    @Email @NotBlank String to,
    List<@Email String> cc,
    List<@Email String> bcc,
    @Email String replyTo,
    @NotBlank @Size(max = 998) String subject,
    /** Template name without path prefix, e.g. "welcome", "password-reset". */
    @NotBlank String templateName,
    /** Variables injected into the Thymeleaf context. */
    @NotNull Map<String, Object> variables,
    String correlationId
) {}
