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
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URL;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Order Service — the core business logic orchestrating all AWS integrations.
 *
 * <p>This service demonstrates how to coordinate:
 * <ul>
 *   <li><strong>RDS (JPA)</strong> — persist order state</li>
 *   <li><strong>ElastiCache (Redis)</strong> — cache frequently accessed orders</li>
 *   <li><strong>MSK (Kafka)</strong> — publish domain events via Transactional Outbox</li>
 *   <li><strong>SQS</strong> — queue async processing tasks</li>
 *   <li><strong>SNS</strong> — fan-out status change notifications</li>
 *   <li><strong>S3</strong> — store and retrieve invoice documents</li>
 * </ul>
 *
 * <p><strong>Transactional Outbox Pattern:</strong> Kafka events are written to the
 * {@code outbox_events} table in the SAME DB transaction as the order entity.
 * The {@link com.cloud.masterclass.outbox.OutboxRelay} then picks them up and
 * publishes to Kafka asynchronously. This guarantees at-least-once delivery
 * with no dual-write inconsistency.
 *
 * <p>All operations are instrumented with Micrometer metrics exposed at
 * {@code /actuator/prometheus} and scraped by Prometheus → Grafana.
 */
@Service
@Transactional
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    // Dependencies
    private final OrderRepository orderRepository;
    private final S3StorageService s3StorageService;
    private final OutboxService outboxService;        // replaces direct KafkaOrderProducer
    private final SqsMessageProducer sqsProducer;
    private final SnsNotificationService snsService;

    // Metrics
    private final Counter ordersCreatedCounter;
    private final Counter ordersStatusChangedCounter;
    private final Timer orderCreateTimer;

    public OrderService(OrderRepository orderRepository,
                        S3StorageService s3StorageService,
                        OutboxService outboxService,
                        SqsMessageProducer sqsProducer,
                        SnsNotificationService snsService,
                        MeterRegistry meterRegistry) {
        this.orderRepository = orderRepository;
        this.s3StorageService = s3StorageService;
        this.outboxService = outboxService;
        this.sqsProducer = sqsProducer;
        this.snsService = snsService;
        this.ordersCreatedCounter = Counter.builder("orders.created")
                .description("Total number of orders created").register(meterRegistry);
        this.ordersStatusChangedCounter = Counter.builder("orders.status.changed")
                .description("Total order status changes").register(meterRegistry);
        this.orderCreateTimer = Timer.builder("orders.create.duration")
                .description("Time to create an order (DB + outbox + SQS)").register(meterRegistry);
    }

    // ---------------------------------------------------------------
    // Create Order
    // ---------------------------------------------------------------

    /**
     * Create a new order — persists to RDS and writes an outbox event atomically.
     *
     * <p><strong>Transactional Outbox Pattern in action:</strong>
     * Both the {@code orders} row and the {@code outbox_events} row are written
     * in a single DB transaction. The {@link com.cloud.masterclass.outbox.OutboxRelay}
     * picks up the outbox row and publishes to Kafka asynchronously.
     * This eliminates the dual-write problem (no lost Kafka events on crash).
     */
    public OrderDto.Response createOrder(OrderDto.CreateRequest request) {
        return orderCreateTimer.record(() -> {
            log.info("Creating order for customer={} product={}",
                    request.getCustomerId(), request.getProductName());

            BigDecimal totalAmount = request.getUnitPrice()
                    .multiply(BigDecimal.valueOf(request.getQuantity()));

            Order order = Order.builder()
                    .orderReference(UUID.randomUUID().toString())
                    .customerId(request.getCustomerId())
                    .customerEmail(request.getCustomerEmail())
                    .productName(request.getProductName())
                    .quantity(request.getQuantity())
                    .unitPrice(request.getUnitPrice())
                    .totalAmount(totalAmount)
                    .status(OrderStatus.PENDING)
                    .build();

            // 1. Persist order to RDS (PostgreSQL) — within the transaction
            Order savedOrder = orderRepository.save(order);
            log.info("Order saved to RDS: id={} ref={}", savedOrder.getId(), savedOrder.getOrderReference());

            // 2. Write outbox event — SAME transaction as the order save above.
            //    The OutboxRelay will pick this up and publish to Kafka (MSK).
            //    If this JVM crashes before the relay runs, the event is NOT lost —
            //    it stays in the DB as PENDING and will be relayed on restart.
            OrderEvent orderEvent = buildOrderEvent(savedOrder, OrderEvent.TYPE_ORDER_CREATED, null);
            outboxService.saveEvent(orderEvent);

            // 3. Send to SQS for async downstream processing (best-effort, outside TX)
            String sqsMessageId = sqsProducer.sendOrderEvent(orderEvent);
            savedOrder.setSqsMessageId(sqsMessageId);
            orderRepository.save(savedOrder);

            // 4. Fan-out via SNS (best-effort, outside TX)
            snsService.publishOrderEvent(orderEvent);

            ordersCreatedCounter.increment();
            log.info("Order created successfully: ref={}", savedOrder.getOrderReference());

            return mapToResponse(savedOrder, null);
        });
    }

    // ---------------------------------------------------------------
    // Read Operations (with Redis caching)
    // ---------------------------------------------------------------

    /**
     * Get an order by reference — cached in Redis (ElastiCache) for 5 minutes.
     *
     * <p>{@code @Cacheable} checks Redis first; if not found (cache miss),
     * it calls the DB and stores the result in Redis for future requests.
     *
     * <p>Cache key: {@code masterclass::orders::order-ref-xyz}
     */
    @Cacheable(value = "orders", key = "#orderReference")
    @Transactional(readOnly = true)
    public OrderDto.Response getOrderByReference(String orderReference) {
        log.debug("Cache MISS for order ref={} — querying RDS", orderReference);
        Order order = orderRepository.findByOrderReference(orderReference)
                .orElseThrow(() -> new OrderNotFoundException(orderReference));

        URL presignedUrl = null;
        if (order.getInvoiceS3Key() != null) {
            presignedUrl = s3StorageService.generatePresignedDownloadUrl(order.getInvoiceS3Key());
        }
        return mapToResponse(order, presignedUrl);
    }

    /**
     * Get all orders for a customer — cached per customerId with a 2-minute TTL.
     */
    @Cacheable(value = "customer-orders", key = "#customerId")
    @Transactional(readOnly = true)
    public List<OrderDto.Response> getOrdersByCustomer(String customerId) {
        log.debug("Fetching orders for customer={} from RDS", customerId);
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(o -> mapToResponse(o, null))
                .collect(Collectors.toList());
    }

    /**
     * Get paginated orders — not cached (pagination is hard to cache correctly).
     */
    @Transactional(readOnly = true)
    public Page<OrderDto.Response> getOrders(Pageable pageable) {
        return orderRepository.findAll(pageable).map(o -> mapToResponse(o, null));
    }

    // ---------------------------------------------------------------
    // Update Order Status
    // ---------------------------------------------------------------

    /**
     * Update an order's status — updates RDS, evicts/updates Redis, publishes events.
     *
     * <p>{@code @CachePut} updates the cached entry AFTER a successful DB write.
     * {@code @CacheEvict} clears the customer-orders list cache since it's now stale.
     */
    @CachePut(value = "orders", key = "#orderReference")
    @CacheEvict(value = "customer-orders", key = "#result.customerId")
    public OrderDto.Response updateOrderStatus(String orderReference, OrderStatus newStatus) {
        log.info("Updating order status: ref={} newStatus={}", orderReference, newStatus);

        Order order = orderRepository.findByOrderReference(orderReference)
                .orElseThrow(() -> new OrderNotFoundException(orderReference));

        OrderStatus previousStatus = order.getStatus();
        order.setStatus(newStatus);
        Order savedOrder = orderRepository.save(order);

        // Write to outbox (same transaction) + best-effort SQS/SNS
        OrderEvent event = buildOrderEvent(savedOrder, OrderEvent.TYPE_ORDER_STATUS_CHANGED, previousStatus);
        outboxService.saveEvent(event);
        sqsProducer.sendOrderEvent(event);
        snsService.publishOrderEvent(event);

        ordersStatusChangedCounter.increment();
        log.info("Order status updated: ref={} {} → {}", orderReference, previousStatus, newStatus);

        return mapToResponse(savedOrder, null);
    }

    // ---------------------------------------------------------------
    // Invoice upload to S3
    // ---------------------------------------------------------------

    /**
     * Upload an invoice PDF to S3 and link the S3 key to the order.
     *
     * <p>Returns a presigned URL so the caller can share a direct download link.
     */
    @CacheEvict(value = "orders", key = "#orderReference")
    public String uploadInvoice(String orderReference, byte[] pdfBytes) {
        Order order = orderRepository.findByOrderReference(orderReference)
                .orElseThrow(() -> new OrderNotFoundException(orderReference));

        String s3Key = S3StorageService.invoiceKey(orderReference);
        s3StorageService.uploadFile(s3Key, pdfBytes, "application/pdf");

        order.setInvoiceS3Key(s3Key);
        orderRepository.save(order);

        // Notify all consumers that the invoice is ready — outbox for Kafka guarantee
        OrderEvent event = buildOrderEvent(order, OrderEvent.TYPE_INVOICE_UPLOADED, null);
        event.setInvoiceS3Key(s3Key);
        outboxService.saveEvent(event);
        snsService.publishOrderEvent(event);

        URL presignedUrl = s3StorageService.generatePresignedDownloadUrl(s3Key);
        log.info("Invoice uploaded to S3 for order={}: key={}", orderReference, s3Key);
        return presignedUrl.toString();
    }

    // ---------------------------------------------------------------
    // Scheduled jobs
    // ---------------------------------------------------------------

    /**
     * Detect stuck orders — scheduled every 5 minutes.
     * If orders remain in PROCESSING for > 30 minutes, send an SNS alert.
     * This is the kind of operational safety net required in production.
     */
    @Scheduled(fixedRateString = "${scheduling.stuck-orders-check-ms:300000}")
    @Transactional(readOnly = true)
    public void detectStuckOrders() {
        Instant threshold = Instant.now().minus(30, ChronoUnit.MINUTES);
        List<Order> stuckOrders = orderRepository.findStuckProcessingOrders(threshold);
        if (!stuckOrders.isEmpty()) {
            log.warn("Found {} orders stuck in PROCESSING state", stuckOrders.size());
            String alertMessage = String.format(
                    "%d orders have been stuck in PROCESSING for >30 minutes: %s",
                    stuckOrders.size(),
                    stuckOrders.stream().map(Order::getOrderReference).collect(Collectors.joining(", ")));
            snsService.sendOperationalAlert("STUCK_ORDERS", alertMessage);
        }
    }

    // ---------------------------------------------------------------
    // Mapper helpers
    // ---------------------------------------------------------------

    private OrderDto.Response mapToResponse(Order order, URL presignedUrl) {
        return OrderDto.Response.builder()
                .id(order.getId())
                .orderReference(order.getOrderReference())
                .customerId(order.getCustomerId())
                .customerEmail(order.getCustomerEmail())
                .productName(order.getProductName())
                .quantity(order.getQuantity())
                .unitPrice(order.getUnitPrice())
                .totalAmount(order.getTotalAmount())
                .invoiceS3Key(order.getInvoiceS3Key())
                .invoiceDownloadUrl(presignedUrl != null ? presignedUrl.toString() : null)
                .status(order.getStatus())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    private OrderEvent buildOrderEvent(Order order, String eventType, OrderStatus previousStatus) {
        return OrderEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .orderReference(order.getOrderReference())
                .customerId(order.getCustomerId())
                .customerEmail(order.getCustomerEmail())
                .productName(order.getProductName())
                .quantity(order.getQuantity())
                .totalAmount(order.getTotalAmount())
                .status(order.getStatus())
                .previousStatus(previousStatus)
                .invoiceS3Key(order.getInvoiceS3Key())
                .build();
    }
}
