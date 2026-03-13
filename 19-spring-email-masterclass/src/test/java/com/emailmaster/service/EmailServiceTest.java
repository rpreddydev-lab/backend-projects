package com.emailmaster.service;

import com.emailmaster.config.EmailProperties;
import com.emailmaster.domain.EmailRecord;
import com.emailmaster.domain.EmailStatus;
import com.emailmaster.domain.EmailType;
import com.emailmaster.dto.BulkEmailRequest;
import com.emailmaster.dto.EmailResponse;
import com.emailmaster.dto.SimpleEmailRequest;
import com.emailmaster.dto.TemplateEmailRequest;
import com.emailmaster.exception.EmailNotFoundException;
import com.emailmaster.repository.EmailRecordRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("EmailService unit tests")
class EmailServiceTest {

    @Mock JavaMailSender mailSender;
    @Mock EmailBuilder emailBuilder;
    @Mock EmailTemplateService templateService;
    @Mock EmailRecordRepository repository;

    EmailService service;

    @BeforeEach
    void setUp() {
        EmailProperties props = new EmailProperties();
        props.setDefaultFrom("test@emailmaster.com");
        props.setDefaultFromName("Test");
        props.setMaxRetryAttempts(3);
        props.setAsyncPoolSize(2);

        service = new EmailService(
            mailSender, emailBuilder, templateService,
            repository, props, new SimpleMeterRegistry());

        // Stub save to return the record passed in (with id set)
        when(repository.save(any(EmailRecord.class))).thenAnswer(inv -> {
            EmailRecord r = inv.getArgument(0);
            if (r.getId() == null) r.setId(java.util.UUID.randomUUID().toString());
            return r;
        });
    }

    // ── sendSimple ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("sendSimple plain-text: record saved with SENT status")
    void sendSimplePlainText_success() throws Exception {
        MimeMessage mockMessage = mock(MimeMessage.class);
        when(emailBuilder.buildPlainText(any(), any(), any(), any(), any(), any()))
            .thenReturn(mockMessage);

        SimpleEmailRequest req = new SimpleEmailRequest(
            "bob@example.com", null, null, null,
            "Hello", "World", false, EmailType.PLAIN_TEXT, "corr-1");

        EmailResponse response = service.sendSimple(req);

        assertThat(response.status()).isEqualTo(EmailStatus.SENT);
        assertThat(response.recipient()).isEqualTo("bob@example.com");
        assertThat(response.correlationId()).isEqualTo("corr-1");
        verify(mailSender).send(mockMessage);
        verify(repository, atLeastOnce()).save(any(EmailRecord.class));
    }

    @Test
    @DisplayName("sendSimple HTML: buildHtml is invoked")
    void sendSimpleHtml_callsBuildHtml() throws Exception {
        MimeMessage mockMessage = mock(MimeMessage.class);
        when(emailBuilder.buildHtml(any(), any(), any(), any(), any(), any()))
            .thenReturn(mockMessage);

        SimpleEmailRequest req = new SimpleEmailRequest(
            "alice@example.com", null, null, null,
            "HTML test", "<h1>Hello</h1>", true, EmailType.HTML, null);

        service.sendSimple(req);

        verify(emailBuilder).buildHtml(eq("alice@example.com"), eq("HTML test"),
                                        eq("<h1>Hello</h1>"), isNull(), isNull(), isNull());
        verify(emailBuilder, never()).buildPlainText(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("sendSimple: FAILED status on mail exception")
    void sendSimple_mailException_statusFailed() throws Exception {
        MimeMessage mockMessage = mock(MimeMessage.class);
        when(emailBuilder.buildPlainText(any(), any(), any(), any(), any(), any()))
            .thenReturn(mockMessage);
        doThrow(new org.springframework.mail.MailSendException("SMTP down"))
            .when(mailSender).send(mockMessage);

        SimpleEmailRequest req = new SimpleEmailRequest(
            "fail@example.com", null, null, null,
            "Fail", "body", false, EmailType.PLAIN_TEXT, null);

        assertThatThrownBy(() -> service.sendSimple(req))
            .isInstanceOf(com.emailmaster.exception.EmailSendException.class);

        ArgumentCaptor<EmailRecord> captor = ArgumentCaptor.forClass(EmailRecord.class);
        verify(repository, atLeastOnce()).save(captor.capture());
        List<EmailRecord> saved = captor.getAllValues();
        // Last saved record should be FAILED or PERMANENTLY_FAILED
        EmailRecord last = saved.get(saved.size() - 1);
        assertThat(last.getStatus()).isIn(EmailStatus.FAILED, EmailStatus.PERMANENTLY_FAILED);
    }

    // ── sendBulk ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("sendBulk: returns one response per recipient")
    void sendBulk_returnsResponsePerRecipient() throws Exception {
        MimeMessage mockMsg = mock(MimeMessage.class);
        when(emailBuilder.buildPlainText(any(), any(), any(), any(), any(), any()))
            .thenReturn(mockMsg);

        List<SimpleEmailRequest> emails = List.of(
            new SimpleEmailRequest("a@x.com", null, null, null, "S1", "B1", false, EmailType.PLAIN_TEXT, null),
            new SimpleEmailRequest("b@x.com", null, null, null, "S2", "B2", false, EmailType.PLAIN_TEXT, null),
            new SimpleEmailRequest("c@x.com", null, null, null, "S3", "B3", false, EmailType.PLAIN_TEXT, null)
        );
        BulkEmailRequest bulk = new BulkEmailRequest(emails);

        List<EmailResponse> responses = service.sendBulk(bulk);

        assertThat(responses).hasSize(3);
        verify(mailSender, times(3)).send(mockMsg);
    }

    // ── sendTemplate ────────────────────────────────────────────────────────

    @Test
    @DisplayName("sendTemplate: renders template and sends HTML email")
    void sendTemplate_rendersAndSends() throws Exception {
        when(templateService.render(eq("welcome"), anyMap()))
            .thenReturn("<html>Welcome</html>");
        MimeMessage mockMsg = mock(MimeMessage.class);
        when(emailBuilder.buildHtml(any(), any(), any(), any(), any(), any()))
            .thenReturn(mockMsg);

        TemplateEmailRequest req = new TemplateEmailRequest(
            "user@test.com", null, null, null,
            "Welcome!", "welcome",
            Map.of("name", "Alice", "baseUrl", "http://localhost"), "corr-2");

        EmailResponse resp = service.sendTemplate(req);

        assertThat(resp.status()).isEqualTo(EmailStatus.SENT);
        verify(templateService).render(eq("welcome"), anyMap());
        verify(emailBuilder).buildHtml(eq("user@test.com"), eq("Welcome!"),
                                        eq("<html>Welcome</html>"), isNull(), isNull(), isNull());
    }

    // ── getStatus ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("getStatus: returns correct DTO for existing record")
    void getStatus_existing() {
        EmailRecord r = new EmailRecord();
        r.setId("test-id");
        r.setRecipient("x@y.com");
        r.setSubject("Sub");
        r.setEmailType(EmailType.PLAIN_TEXT);
        r.setStatus(EmailStatus.SENT);
        r.setAttempts(1);
        r.setMaxAttempts(3);
        when(repository.findById("test-id")).thenReturn(Optional.of(r));

        var dto = service.getStatus("test-id");

        assertThat(dto.id()).isEqualTo("test-id");
        assertThat(dto.status()).isEqualTo(EmailStatus.SENT);
        assertThat(dto.recipient()).isEqualTo("x@y.com");
    }

    @Test
    @DisplayName("getStatus: throws EmailNotFoundException for unknown id")
    void getStatus_notFound() {
        when(repository.findById("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getStatus("nope"))
            .isInstanceOf(EmailNotFoundException.class);
    }

    // ── retryFailed ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("retryFailed: throws IllegalStateException if status is not FAILED")
    void retryFailed_notFailed_throws() {
        EmailRecord r = new EmailRecord();
        r.setId("x");
        r.setStatus(EmailStatus.SENT);
        when(repository.findById("x")).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> service.retryFailed("x"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("not in FAILED state");
    }
}
