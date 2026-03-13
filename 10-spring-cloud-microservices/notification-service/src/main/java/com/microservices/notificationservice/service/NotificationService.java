package com.microservices.notificationservice.service;

import com.microservices.notificationservice.event.OrderEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Notification Service — sends emails for order lifecycle events.
 *
 * <p>{@code @RefreshScope} — when Cloud Bus fires a refresh, the email subject
 * templates ({@code notification.email.*-subject}) are reloaded from Config Server
 * without restarting the service. This is the core use-case for Spring Cloud Bus
 * in production: changing email copy, feature flags, or thresholds in real time.
 */
@Service
@RefreshScope
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final JavaMailSender mailSender;

    @Value("${notification.email.from:noreply@example.com}")
    private String fromAddress;

    @Value("${notification.email.order-placed-subject:Your order {orderRef} has been placed!}")
    private String orderPlacedSubject;

    @Value("${notification.email.order-cancelled-subject:Your order {orderRef} has been cancelled}")
    private String orderCancelledSubject;

    public NotificationService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOrderPlacedEmail(OrderEvent event) {
        String subject = orderPlacedSubject.replace("{orderRef}", event.getOrderReference());
        String body = String.format(
            "Dear Customer %s,%n%n" +
            "Your order %s for %d x %s has been placed successfully.%n" +
            "Total amount: £%.2f%n%n" +
            "We will notify you when it's confirmed.",
            event.getCustomerId(),
            event.getOrderReference(),
            event.getQuantity(),
            event.getProductCode(),
            event.getTotalAmount()
        );
        sendEmail(event.getCustomerId() + "@example.com", subject, body);
    }

    public void sendOrderConfirmedEmail(OrderEvent event) {
        String subject = "Order " + event.getOrderReference() + " confirmed!";
        String body = "Your order " + event.getOrderReference() + " has been confirmed and is being processed.";
        sendEmail(event.getCustomerId() + "@example.com", subject, body);
    }

    public void sendOrderShippedEmail(OrderEvent event) {
        String subject = "Your order " + event.getOrderReference() + " is on its way!";
        String body = "Order " + event.getOrderReference() + " has been shipped. Track it in your account.";
        sendEmail(event.getCustomerId() + "@example.com", subject, body);
    }

    public void sendOrderDeliveredEmail(OrderEvent event) {
        String subject = "Order " + event.getOrderReference() + " delivered!";
        String body = "Your order " + event.getOrderReference() + " has been delivered. Enjoy!";
        sendEmail(event.getCustomerId() + "@example.com", subject, body);
    }

    public void sendOrderCancelledEmail(OrderEvent event) {
        String subject = orderCancelledSubject.replace("{orderRef}", event.getOrderReference());
        String body = "Your order " + event.getOrderReference() + " has been cancelled.";
        sendEmail(event.getCustomerId() + "@example.com", subject, body);
    }

    private void sendEmail(String to, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            log.info("Email sent to={} subject={}", to, subject);
        } catch (Exception e) {
            // Log but don't fail — email is best-effort in dev
            log.warn("Failed to send email to={}: {}", to, e.getMessage());
        }
    }
}
