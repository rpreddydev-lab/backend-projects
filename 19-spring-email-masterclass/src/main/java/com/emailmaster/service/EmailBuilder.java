package com.emailmaster.service;

import com.emailmaster.config.EmailProperties;
import jakarta.mail.internet.MimeMessage;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Fluent builder for MimeMessage composition.
 *
 * <p>Covers:
 * <ul>
 *   <li>Plain-text body</li>
 *   <li>HTML body</li>
 *   <li>CC / BCC / Reply-To headers</li>
 *   <li>Regular file attachments</li>
 *   <li>Inline (embedded) images via Content-ID</li>
 *   <li>In-memory byte[] attachments</li>
 * </ul>
 */
@Component
public class EmailBuilder {

    private final JavaMailSender mailSender;
    private final EmailProperties props;

    public EmailBuilder(JavaMailSender mailSender, EmailProperties props) {
        this.mailSender = mailSender;
        this.props = props;
    }

    /**
     * Build a plain-text email.
     */
    public MimeMessage buildPlainText(String to, String subject, String text) throws Exception {
        return buildPlainText(to, subject, text, null, null, null);
    }

    public MimeMessage buildPlainText(String to, String subject, String text,
                                       List<String> cc, List<String> bcc,
                                       String replyTo) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
        applyHeaders(helper, to, cc, bcc, replyTo, subject);
        helper.setText(text, false);
        return message;
    }

    /**
     * Build an HTML email.
     */
    public MimeMessage buildHtml(String to, String subject, String htmlBody) throws Exception {
        return buildHtml(to, subject, htmlBody, null, null, null);
    }

    public MimeMessage buildHtml(String to, String subject, String htmlBody,
                                  List<String> cc, List<String> bcc,
                                  String replyTo) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        applyHeaders(helper, to, cc, bcc, replyTo, subject);
        helper.setText(htmlBody, true);
        return message;
    }

    /**
     * Build an HTML email with file attachments.
     *
     * @param attachments map of filename → file bytes
     */
    public MimeMessage buildWithAttachments(String to, String subject, String htmlBody,
                                             List<String> cc, List<String> bcc,
                                             String replyTo,
                                             Map<String, byte[]> attachments) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        applyHeaders(helper, to, cc, bcc, replyTo, subject);
        helper.setText(htmlBody, true);
        for (Map.Entry<String, byte[]> entry : attachments.entrySet()) {
            helper.addAttachment(entry.getKey(), new ByteArrayResource(entry.getValue()));
        }
        return message;
    }

    /**
     * Build an HTML email with MultipartFile attachments (from web upload).
     */
    public MimeMessage buildWithMultipartAttachments(String to, String subject, String htmlBody,
                                                      List<MultipartFile> files) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        applyHeaders(helper, to, null, null, null, subject);
        helper.setText(htmlBody, true);
        for (MultipartFile file : files) {
            helper.addAttachment(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment",
                new ByteArrayResource(file.getBytes())
            );
        }
        return message;
    }

    /**
     * Build an HTML email with inline (embedded) images.
     *
     * <p>In the HTML body reference images as {@code <img src="cid:logo"/>}.
     * Pass {@code "logo" → classPath} in the {@code inlineImages} map.
     *
     * @param inlineImages map of Content-ID → classpath resource path
     */
    public MimeMessage buildWithInlineImages(String to, String subject, String htmlBody,
                                              Map<String, String> inlineImages) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        applyHeaders(helper, to, null, null, null, subject);
        helper.setText(htmlBody, true);
        for (Map.Entry<String, String> entry : inlineImages.entrySet()) {
            ClassPathResource resource = new ClassPathResource(entry.getValue());
            String contentType = resolveImageContentType(entry.getValue());
            helper.addInline(entry.getKey(), resource, contentType);
        }
        return message;
    }

    // ── private helpers ────────────────────────────────────────────────────

    private void applyHeaders(MimeMessageHelper helper, String to,
                               List<String> cc, List<String> bcc,
                               String replyTo, String subject) throws Exception {
        helper.setFrom(props.getDefaultFrom(), props.getDefaultFromName());
        helper.setTo(to);
        if (cc != null && !cc.isEmpty()) {
            helper.setCc(cc.toArray(String[]::new));
        }
        if (bcc != null && !bcc.isEmpty()) {
            helper.setBcc(bcc.toArray(String[]::new));
        }
        if (replyTo != null && !replyTo.isBlank()) {
            helper.setReplyTo(replyTo);
        }
        helper.setSubject(subject);
    }

    private String resolveImageContentType(String resourcePath) {
        String lower = resourcePath.toLowerCase();
        if (lower.endsWith(".png"))  return "image/png";
        if (lower.endsWith(".gif"))  return "image/gif";
        if (lower.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }
}
