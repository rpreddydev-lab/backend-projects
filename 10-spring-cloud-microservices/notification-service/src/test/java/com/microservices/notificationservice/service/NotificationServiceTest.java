package com.microservices.notificationservice.service;

import com.microservices.notificationservice.event.OrderEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for {@link NotificationService}.
 *
 * Spring Cloud concepts exercised:
 * - @RefreshScope: email subject templates are @Value-injected fields; tests use
 *   ReflectionTestUtils to simulate a Cloud Bus refresh changing those values.
 * - JavaMailSender is mocked — no real SMTP needed.
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(mailSender);
        // Inject @Value fields (normally from Config Server via Cloud Bus @RefreshScope)
        ReflectionTestUtils.setField(notificationService, "fromAddress", "noreply@test.com");
        ReflectionTestUtils.setField(notificationService, "orderPlacedSubject",
                "Your order {orderRef} has been placed!");
        ReflectionTestUtils.setField(notificationService, "orderCancelledSubject",
                "Your order {orderRef} has been cancelled");
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private OrderEvent orderPlacedEvent() {
        OrderEvent e = new OrderEvent();
        e.setEventType(OrderEvent.Type.ORDER_PLACED);
        e.setOrderReference("ORD-TEST001");
        e.setCustomerId("customer123");
        e.setProductCode("SKU-WIDGET");
        e.setQuantity(2);
        e.setTotalAmount(new BigDecimal("49.98"));
        e.setStatus("PENDING");
        return e;
    }

    private OrderEvent orderCancelledEvent() {
        OrderEvent e = new OrderEvent();
        e.setEventType(OrderEvent.Type.ORDER_CANCELLED);
        e.setOrderReference("ORD-TEST002");
        e.setCustomerId("customer456");
        e.setProductCode("SKU-GADGET");
        e.setQuantity(1);
        e.setTotalAmount(new BigDecimal("99.99"));
        e.setStatus("CANCELLED");
        return e;
    }

    // ── sendOrderPlacedEmail ──────────────────────────────────────────────────

    @Test
    @DisplayName("sendOrderPlacedEmail — sends email with substituted order reference in subject")
    void sendOrderPlacedEmail_substitutesOrderRef() {
        OrderEvent event = orderPlacedEvent();

        notificationService.sendOrderPlacedEmail(event);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage sent = captor.getValue();
        assertThat(sent.getFrom()).isEqualTo("noreply@test.com");
        assertThat(sent.getTo()).containsExactly("customer123@example.com");
        assertThat(sent.getSubject()).isEqualTo("Your order ORD-TEST001 has been placed!");
        assertThat(sent.getText()).contains("customer123");
        assertThat(sent.getText()).contains("ORD-TEST001");
        assertThat(sent.getText()).contains("SKU-WIDGET");
    }

    @Test
    @DisplayName("sendOrderPlacedEmail — body includes quantity and total amount")
    void sendOrderPlacedEmail_bodyContainsOrderDetails() {
        notificationService.sendOrderPlacedEmail(orderPlacedEvent());

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        String body = captor.getValue().getText();
        assertThat(body).contains("2");        // quantity
        assertThat(body).contains("49.98");    // total amount
    }

    // ── sendOrderCancelledEmail ───────────────────────────────────────────────

    @Test
    @DisplayName("sendOrderCancelledEmail — sends email with substituted order reference")
    void sendOrderCancelledEmail_correctSubjectAndRecipient() {
        OrderEvent event = orderCancelledEvent();

        notificationService.sendOrderCancelledEmail(event);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage sent = captor.getValue();
        assertThat(sent.getSubject()).isEqualTo("Your order ORD-TEST002 has been cancelled");
        assertThat(sent.getTo()).containsExactly("customer456@example.com");
    }

    // ── sendOrderConfirmedEmail ───────────────────────────────────────────────

    @Test
    @DisplayName("sendOrderConfirmedEmail — sends email mentioning order reference")
    void sendOrderConfirmedEmail_sendsEmail() {
        OrderEvent event = orderPlacedEvent();

        notificationService.sendOrderConfirmedEmail(event);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage sent = captor.getValue();
        assertThat(sent.getSubject()).contains("ORD-TEST001");
        assertThat(sent.getText()).contains("ORD-TEST001");
    }

    // ── @RefreshScope simulation ──────────────────────────────────────────────

    @Test
    @DisplayName("sendOrderPlacedEmail — after Cloud Bus refresh, uses updated subject template")
    void sendOrderPlacedEmail_afterRefresh_usesNewTemplate() {
        // Simulate Cloud Bus refresh updating the subject template
        ReflectionTestUtils.setField(notificationService, "orderPlacedSubject",
                "UPDATED: Order {orderRef} confirmed by ops team");

        notificationService.sendOrderPlacedEmail(orderPlacedEvent());

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        assertThat(captor.getValue().getSubject())
                .isEqualTo("UPDATED: Order ORD-TEST001 confirmed by ops team");
    }

    // ── sendOrderShippedEmail / sendOrderDeliveredEmail ───────────────────────

    @Test
    @DisplayName("sendOrderShippedEmail — sends email with shipped status")
    void sendOrderShippedEmail_sendsEmail() {
        notificationService.sendOrderShippedEmail(orderPlacedEvent());

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        assertThat(captor.getValue().getSubject()).contains("ORD-TEST001");
        assertThat(captor.getValue().getSubject()).containsIgnoringCase("way");
    }

    @Test
    @DisplayName("sendOrderDeliveredEmail — sends email with delivered status")
    void sendOrderDeliveredEmail_sendsEmail() {
        notificationService.sendOrderDeliveredEmail(orderPlacedEvent());

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        assertThat(captor.getValue().getSubject()).containsIgnoringCase("delivered");
    }
}
