package com.emailmaster.dto;

import com.emailmaster.domain.EmailType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request to send a plain-text or HTML email.
 */
public record SimpleEmailRequest(
    @Email @NotBlank String to,
    List<@Email String> cc,
    List<@Email String> bcc,
    @Email String replyTo,
    @NotBlank @Size(max = 998) String subject,
    @NotBlank String body,
    boolean html,
    EmailType emailType,
    String correlationId
) {
    public SimpleEmailRequest {
        emailType = (emailType == null) ? (html ? EmailType.HTML : EmailType.PLAIN_TEXT) : emailType;
    }
}
