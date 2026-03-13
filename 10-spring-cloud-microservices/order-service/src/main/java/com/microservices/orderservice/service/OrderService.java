package com.microservices.orderservice.service;

import com.microservices.orderservice.client.InventoryClient;
import com.microservices.orderservice.dto.InventoryResponse;
import com.microservices.orderservice.dto.OrderDto;
import com.microservices.orderservice.event.OrderEvent;
import com.microservices.orderservice.exception.InsufficientStockException;
import com.microservices.orderservice.exception.OrderNotFoundException;
import com.microservices.orderservice.model.Order;
import com.microservices.orderservice.model.OrderStatus;
import com.microservices.orderservice.repository.OrderRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Order business logic.
 *
 * <p><strong>Spring Cloud features used here:</strong>
 * <ul>
 *   <li><b>OpenFeign</b> — {@link InventoryClient} is a Feign proxy; calling it
 *       automatically uses LoadBalancer to pick a healthy inventory-service instance.</li>
 *   <li><b>Resilience4j</b> — CB/Retry/Bulkhead/TimeLimiter wrap the Feign call
 *       via annotations on the {@link InventoryClient} interface.</li>
 *   <li><b>Spring Cloud Stream / StreamBridge</b> — {@link StreamBridge#send} publishes
 *       {@link OrderEvent} to the {@code order-events} Kafka topic without coupling
 *       the service to a specific Kafka producer bean.</li>
 *   <li><b>Micrometer {@code @Observed}</b> — auto-creates a span for each method
 *       that is linked to the current distributed trace propagated from the Gateway.</li>
 * </ul>
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final InventoryClient inventoryClient;
    private final StreamBridge streamBridge;

    private final Counter ordersCreatedCounter;
    private final Counter ordersFailedCounter;

    public OrderService(OrderRepository orderRepository,
                        InventoryClient inventoryClient,
                        StreamBridge streamBridge,
                        MeterRegistry meterRegistry) {
        this.orderRepository = orderRepository;
        this.inventoryClient = inventoryClient;
        this.streamBridge    = streamBridge;
        this.ordersCreatedCounter = Counter.builder("orders.created")
                .description("Total orders successfully placed")
                .register(meterRegistry);
        this.ordersFailedCounter  = Counter.builder("orders.failed")
                .description("Total orders rejected (stock, CB, etc.)")
                .register(meterRegistry);
    }

    /**
     * Place a new order.
     *
     * <ol>
     *   <li>Calls inventory-service via Feign to check stock availability.</li>
     *   <li>If in stock: saves the order, reserves stock, publishes OrderPlaced event.</li>
     *   <li>If not in stock or CB open: throws {@link InsufficientStockException}.</li>
     * </ol>
     */
    @Transactional
    @Observed(name = "order.create", contextualName = "createOrder")
    public OrderDto.Response createOrder(OrderDto.CreateRequest request) {
        log.info("Creating order for customer={} product={} qty={}",
            request.getCustomerId(), request.getProductCode(), request.getQuantity());

        // ── Step 1: Check inventory (Feign + LoadBalancer + CB + Retry) ──────
        InventoryResponse inventory = inventoryClient.checkAvailability(
            request.getProductCode(), request.getQuantity());

        if (!inventory.isInStock()) {
            log.warn("Product {} not in stock: {}", request.getProductCode(), inventory.getMessage());
            ordersFailedCounter.increment();
            throw new InsufficientStockException(
                "Product " + request.getProductCode() + " has insufficient stock. " +
                "Available: " + inventory.getAvailableQuantity());
        }

        // ── Step 2: Persist order ─────────────────────────────────────────────
        Order order = new Order();
        order.setCustomerId(request.getCustomerId());
        order.setProductCode(request.getProductCode());
        order.setProductName(request.getProductName());
        order.setQuantity(request.getQuantity());
        order.setUnitPrice(request.getUnitPrice());
        order.setTotalAmount(
            request.getUnitPrice().multiply(BigDecimal.valueOf(request.getQuantity())));
        order.setStatus(OrderStatus.PENDING);
        Order saved = orderRepository.save(order);

        // ── Step 3: Reserve inventory ─────────────────────────────────────────
        inventoryClient.reserveStock(request.getProductCode(), request.getQuantity());

        // ── Step 4: Publish OrderPlaced event via Spring Cloud Stream ─────────
        OrderEvent event = new OrderEvent(
            OrderEvent.Type.ORDER_PLACED,
            saved.getOrderReference(),
            saved.getCustomerId(),
            saved.getProductCode(),
            saved.getQuantity(),
            saved.getTotalAmount(),
            saved.getStatus().name()
        );
        // StreamBridge.send("binding-name", payload) — decoupled from Kafka template
        streamBridge.send("orderEvents-out-0",
            MessageBuilder.withPayload(event)
                .setHeader("eventType", event.getEventType().name())
                .setHeader("orderRef", event.getOrderReference())
                .build());

        log.info("Order {} created successfully", saved.getOrderReference());
        ordersCreatedCounter.increment();

        return toResponse(saved);
    }

    @Observed(name = "order.get", contextualName = "getOrder")
    public OrderDto.Response getOrder(String orderReference) {
        Order order = orderRepository.findByOrderReference(orderReference)
            .orElseThrow(() -> new OrderNotFoundException(
                "Order not found: " + orderReference));
        return toResponse(order);
    }

    public List<OrderDto.Response> getOrdersByCustomer(String customerId) {
        return orderRepository.findByCustomerId(customerId)
            .stream().map(this::toResponse).toList();
    }

    @Transactional
    @Observed(name = "order.cancel", contextualName = "cancelOrder")
    public OrderDto.Response cancelOrder(String orderReference) {
        Order order = orderRepository.findByOrderReference(orderReference)
            .orElseThrow(() -> new OrderNotFoundException(orderReference));

        if (order.getStatus() == OrderStatus.SHIPPED ||
            order.getStatus() == OrderStatus.DELIVERED) {
            throw new IllegalStateException(
                "Cannot cancel order in status: " + order.getStatus());
        }

        order.setStatus(OrderStatus.CANCELLED);
        Order saved = orderRepository.save(order);

        OrderEvent event = new OrderEvent(
            OrderEvent.Type.ORDER_CANCELLED,
            saved.getOrderReference(), saved.getCustomerId(),
            saved.getProductCode(), saved.getQuantity(),
            saved.getTotalAmount(), saved.getStatus().name());
        streamBridge.send("orderEvents-out-0",
            MessageBuilder.withPayload(event)
                .setHeader("eventType", event.getEventType().name())
                .build());

        return toResponse(saved);
    }

    // ── Mapper ────────────────────────────────────────────────────────────────

    private OrderDto.Response toResponse(Order o) {
        OrderDto.Response r = new OrderDto.Response();
        r.setId(o.getId());
        r.setOrderReference(o.getOrderReference());
        r.setCustomerId(o.getCustomerId());
        r.setProductCode(o.getProductCode());
        r.setProductName(o.getProductName());
        r.setQuantity(o.getQuantity());
        r.setUnitPrice(o.getUnitPrice());
        r.setTotalAmount(o.getTotalAmount());
        r.setStatus(o.getStatus());
        r.setCreatedAt(o.getCreatedAt());
        r.setUpdatedAt(o.getUpdatedAt());
        return r;
    }
}
