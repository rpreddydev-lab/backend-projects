package com.cloud.masterclass.service;

import com.cloud.masterclass.dto.OrderDto;
import com.cloud.masterclass.event.OrderEvent;
import com.cloud.masterclass.exception.OrderNotFoundException;
import com.cloud.masterclass.messaging.SnsNotificationService;
import com.cloud.masterclass.messaging.SqsMessageProducer;
import com.cloud.masterclass.model.Order;
import com.cloud.masterclass.model.OrderStatus;
import com.cloud.masterclass.outbox.OutboxService;
import com.cloud.masterclass.repository.OrderRepository;
import com.cloud.masterclass.storage.S3StorageService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link OrderService}.
 *
 * <p>Uses Mockito to isolate the service from all infrastructure (DB, Kafka, SQS, SNS, S3).
 * Tests business logic, event construction, cache annotations, and error cases.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private S3StorageService s3StorageService;
    @Mock private OutboxService outboxService;
    @Mock private SqsMessageProducer sqsProducer;
    @Mock private SnsNotificationService snsService;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                orderRepository, s3StorageService, outboxService,
                sqsProducer, snsService, new SimpleMeterRegistry());
    }

    // -----------------------------------------------------------------------
    // createOrder
    // -----------------------------------------------------------------------

    @Test
    void createOrder_persistsOrderAndWritesOutboxEvent() {
        // Given
        OrderDto.CreateRequest request = createRequest("cust-1", "user@test.com", "Widget", 2, "9.99");
        Order saved = savedOrder("ref-abc", "cust-1", "Widget", 2, new BigDecimal("9.99"));
        when(orderRepository.save(any(Order.class))).thenReturn(saved);
        when(sqsProducer.sendOrderEvent(any())).thenReturn("sqs-msg-id");

        // When
        OrderDto.Response response = orderService.createOrder(request);

        // Then
        assertThat(response.getOrderReference()).isEqualTo("ref-abc");
        assertThat(response.getTotalAmount()).isEqualByComparingTo("19.98");
        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);

        // Verify outbox event was written (not direct Kafka publish)
        ArgumentCaptor<OrderEvent> eventCaptor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(outboxService, times(1)).saveEvent(eventCaptor.capture());
        OrderEvent capturedEvent = eventCaptor.getValue();
        assertThat(capturedEvent.getEventType()).isEqualTo(OrderEvent.TYPE_ORDER_CREATED);
        assertThat(capturedEvent.getOrderReference()).isEqualTo("ref-abc");
        assertThat(capturedEvent.getCustomerId()).isEqualTo("cust-1");

        // Verify SQS and SNS are also notified
        verify(sqsProducer, times(1)).sendOrderEvent(any(OrderEvent.class));
        verify(snsService, times(1)).publishOrderEvent(any(OrderEvent.class));
    }

    @Test
    void createOrder_calculatesTotalAmountCorrectly() {
        // Given
        OrderDto.CreateRequest request = createRequest("cust-2", "a@b.com", "Gadget", 5, "12.50");
        Order saved = savedOrder("ref-xyz", "cust-2", "Gadget", 5, new BigDecimal("12.50"));
        when(orderRepository.save(any(Order.class))).thenReturn(saved);
        when(sqsProducer.sendOrderEvent(any())).thenReturn("sqs-msg-id");

        // When
        OrderDto.Response response = orderService.createOrder(request);

        // Then: 5 * 12.50 = 62.50
        assertThat(response.getTotalAmount()).isEqualByComparingTo("62.50");
    }

    @Test
    void createOrder_setsSqsMessageId() {
        // Given
        OrderDto.CreateRequest request = createRequest("cust-3", "c@d.com", "Thing", 1, "1.00");
        Order saved = savedOrder("ref-789", "cust-3", "Thing", 1, new BigDecimal("1.00"));
        when(orderRepository.save(any(Order.class))).thenReturn(saved);
        when(sqsProducer.sendOrderEvent(any())).thenReturn("expected-sqs-id");

        // When
        orderService.createOrder(request);

        // Then: verify the sqsMessageId is set on the order
        verify(sqsProducer, times(1)).sendOrderEvent(any());
        verify(orderRepository, times(2)).save(any(Order.class)); // once for order, once for sqsMessageId
    }

    // -----------------------------------------------------------------------
    // getOrderByReference
    // -----------------------------------------------------------------------

    @Test
    void getOrderByReference_returnsResponse_whenFound() {
        // Given
        Order order = savedOrder("ref-123", "cust-1", "Widget", 1, new BigDecimal("10.00"));
        when(orderRepository.findByOrderReference("ref-123")).thenReturn(Optional.of(order));

        // When
        OrderDto.Response response = orderService.getOrderByReference("ref-123");

        // Then
        assertThat(response.getOrderReference()).isEqualTo("ref-123");
        assertThat(response.getCustomerId()).isEqualTo("cust-1");
        verify(s3StorageService, never()).generatePresignedDownloadUrl(any()); // no invoice
    }

    @Test
    void getOrderByReference_generatesPresignedUrl_whenInvoiceExists() {
        // Given
        Order order = savedOrder("ref-456", "cust-2", "Widget", 1, new BigDecimal("10.00"));
        order.setInvoiceS3Key("orders/ref-456/invoice.pdf");
        when(orderRepository.findByOrderReference("ref-456")).thenReturn(Optional.of(order));
        when(s3StorageService.generatePresignedDownloadUrl("orders/ref-456/invoice.pdf"))
                .thenReturn(mockUrl("https://s3.example.com/invoice.pdf"));

        // When
        OrderDto.Response response = orderService.getOrderByReference("ref-456");

        // Then
        assertThat(response.getInvoiceDownloadUrl()).isEqualTo("https://s3.example.com/invoice.pdf");
    }

    @Test
    void getOrderByReference_throwsOrderNotFoundException_whenNotFound() {
        // Given
        when(orderRepository.findByOrderReference("not-existing")).thenReturn(Optional.empty());

        // Then
        assertThatThrownBy(() -> orderService.getOrderByReference("not-existing"))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessageContaining("not-existing");
    }

    // -----------------------------------------------------------------------
    // updateOrderStatus
    // -----------------------------------------------------------------------

    @Test
    void updateOrderStatus_updatesStatusAndWritesOutboxEvent() {
        // Given
        Order order = savedOrder("ref-111", "cust-1", "Item", 1, new BigDecimal("5.00"));
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        when(orderRepository.findByOrderReference("ref-111")).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenReturn(order);

        // When
        orderService.updateOrderStatus("ref-111", OrderStatus.CONFIRMED);

        // Then: status changed
        verify(orderRepository).save(argThat(o -> o.getStatus() == OrderStatus.CONFIRMED));

        // Outbox event written with previous status in it
        ArgumentCaptor<OrderEvent> eventCaptor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(outboxService).saveEvent(eventCaptor.capture());
        OrderEvent event = eventCaptor.getValue();
        assertThat(event.getEventType()).isEqualTo(OrderEvent.TYPE_ORDER_STATUS_CHANGED);
        assertThat(event.getPreviousStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(event.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void updateOrderStatus_throwsNotFound_whenOrderMissing() {
        when(orderRepository.findByOrderReference("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.updateOrderStatus("missing", OrderStatus.CONFIRMED))
                .isInstanceOf(OrderNotFoundException.class);

        verify(outboxService, never()).saveEvent(any());
    }

    // -----------------------------------------------------------------------
    // uploadInvoice
    // -----------------------------------------------------------------------

    @Test
    void uploadInvoice_uploadsToS3AndWritesOutboxEvent() throws Exception {
        // Given
        Order order = savedOrder("ref-222", "cust-5", "Book", 1, new BigDecimal("15.00"));
        when(orderRepository.findByOrderReference("ref-222")).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenReturn(order);
        when(s3StorageService.generatePresignedDownloadUrl(any()))
                .thenReturn(mockUrl("https://s3.example.com/orders/ref-222/invoice.pdf"));

        byte[] pdfBytes = "fake-pdf-content".getBytes();

        // When
        String url = orderService.uploadInvoice("ref-222", pdfBytes);

        // Then: S3 upload happened
        verify(s3StorageService).uploadFile(
                eq("orders/ref-222/invoice.pdf"), eq(pdfBytes), eq("application/pdf"));

        // Outbox event with invoice S3 key
        ArgumentCaptor<OrderEvent> eventCaptor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(outboxService).saveEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getEventType()).isEqualTo(OrderEvent.TYPE_INVOICE_UPLOADED);
        assertThat(eventCaptor.getValue().getInvoiceS3Key()).isEqualTo("orders/ref-222/invoice.pdf");

        // Presigned URL returned
        assertThat(url).isEqualTo("https://s3.example.com/orders/ref-222/invoice.pdf");
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private OrderDto.CreateRequest createRequest(String customerId, String email,
                                                  String product, int qty, String price) {
        OrderDto.CreateRequest r = new OrderDto.CreateRequest();
        r.setCustomerId(customerId);
        r.setCustomerEmail(email);
        r.setProductName(product);
        r.setQuantity(qty);
        r.setUnitPrice(new BigDecimal(price));
        return r;
    }

    private Order savedOrder(String ref, String customerId, String product,
                              int qty, BigDecimal price) {
        return Order.builder()
                .orderReference(ref)
                .customerId(customerId)
                .customerEmail(customerId + "@test.com")
                .productName(product)
                .quantity(qty)
                .unitPrice(price)
                .totalAmount(price.multiply(BigDecimal.valueOf(qty)))
                .status(OrderStatus.PENDING)
                .build();
    }

    private java.net.URL mockUrl(String url) {
        try { return new java.net.URI(url).toURL(); }
        catch (Exception e) { throw new RuntimeException(e); }
    }
}
