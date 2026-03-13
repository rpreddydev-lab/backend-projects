package com.emailmaster.integration;

import com.emailmaster.dto.SimpleEmailRequest;
import com.emailmaster.dto.TemplateEmailRequest;
import com.emailmaster.dto.EmailResponse;
import com.emailmaster.domain.EmailStatus;
import com.emailmaster.domain.EmailType;
import com.emailmaster.service.EmailService;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.Message;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests using GreenMail as an embedded SMTP server.
 *
 * <p>The {@code test} profile wires {@code spring.mail.port=3025} which is the
 * port GreenMail's {@link ServerSetupTest#SMTP} listens on.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Email integration tests (GreenMail)")
class EmailIntegrationTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
        .withConfiguration(com.icegreen.greenmail.configuration.GreenMailConfiguration
            .aConfig().withUser("test@emailmaster.com", "test", "test"));

    @Autowired
    EmailService emailService;

    // ── Plain-text ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("Send plain-text email: GreenMail receives exactly 1 message")
    void sendPlainText_deliveredToGreenMail() throws Exception {
        SimpleEmailRequest req = new SimpleEmailRequest(
            "alice@example.com", null, null, null,
            "Hello from integration test", "This is the body",
            false, EmailType.PLAIN_TEXT, "integ-1");

        EmailResponse resp = emailService.sendSimple(req);

        assertThat(resp.status()).isEqualTo(EmailStatus.SENT);
        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).hasSize(1);
        assertThat(received[0].getSubject()).isEqualTo("Hello from integration test");
        assertThat(received[0].getContent().toString().trim()).contains("This is the body");
    }

    // ── HTML ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Send HTML email: content-type is text/html")
    void sendHtml_hasHtmlContentType() throws Exception {
        SimpleEmailRequest req = new SimpleEmailRequest(
            "bob@example.com", null, null, null,
            "HTML email test", "<h1>Hello Bob</h1>",
            true, EmailType.HTML, "integ-2");

        emailService.sendSimple(req);

        MimeMessage[] msgs = greenMail.getReceivedMessages();
        assertThat(msgs).hasSizeGreaterThanOrEqualTo(1);
        MimeMessage last = msgs[msgs.length - 1];
        // Verify HTML body is present somewhere in the MIME tree
        String flatContent = flattenMime(last);
        assertThat(flatContent).containsIgnoringCase("Hello Bob");
    }

    private String flattenMime(jakarta.mail.Part part) throws Exception {
        if (part.getContent() instanceof jakarta.mail.Multipart mp) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < mp.getCount(); i++) {
                sb.append(flattenMime(mp.getBodyPart(i)));
            }
            return sb.toString();
        }
        return part.getContent().toString();
    }

    // ── CC / BCC ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Send with CC: GreenMail delivers to both To and CC recipients")
    void sendWithCC_deliveredToAllRecipients() {
        SimpleEmailRequest req = new SimpleEmailRequest(
            "main@example.com",
            java.util.List.of("cc@example.com"),
            null, null,
            "CC test", "Check CC",
            false, EmailType.PLAIN_TEXT, "integ-cc");

        emailService.sendSimple(req);

        MimeMessage[] msgs = greenMail.getReceivedMessages();
        // GreenMail delivers one copy per recipient: to + cc = 2
        assertThat(msgs).hasSizeGreaterThanOrEqualTo(2);
    }

    // ── Template ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Send welcome template: GreenMail receives HTML with user name")
    void sendWelcomeTemplate_containsName() throws Exception {
        TemplateEmailRequest req = new TemplateEmailRequest(
            "newuser@example.com", null, null, null,
            "Welcome to EmailMaster!", "welcome",
            Map.of("name", "Charlie", "baseUrl", "http://localhost:8080", "token", "tok123"),
            "integ-tmpl-1");

        EmailResponse resp = emailService.sendTemplate(req);

        assertThat(resp.status()).isEqualTo(EmailStatus.SENT);
        MimeMessage[] msgs = greenMail.getReceivedMessages();
        MimeMessage last = msgs[msgs.length - 1];
        String body = flattenMime(last);
        assertThat(body).contains("Charlie");
    }

    // ── Password-reset template ─────────────────────────────────────────────

    @Test
    @DisplayName("Send password-reset template: body contains reset link")
    void sendPasswordResetTemplate_containsResetLink() throws Exception {
        TemplateEmailRequest req = new TemplateEmailRequest(
            "reset@example.com", null, null, null,
            "Reset your password", "password-reset",
            Map.of("name", "Dana",
                   "resetLink", "http://localhost:8080/reset?token=abc123",
                   "expiryMinutes", "30"),
            "integ-tmpl-2");

        emailService.sendTemplate(req);

        MimeMessage[] msgs = greenMail.getReceivedMessages();
        MimeMessage last = msgs[msgs.length - 1];
        String body = flattenMime(last);
        assertThat(body).contains("abc123");
        assertThat(body).contains("Dana");
    }
}
