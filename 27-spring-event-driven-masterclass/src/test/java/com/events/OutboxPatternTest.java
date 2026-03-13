package com.events;

import com.events.dto.CreateOrderRequest;
import com.events.model.Order;
import com.events.model.OutboxEvent;
import com.events.outbox.OutboxRelay;
import com.events.repository.OutboxEventRepository;
import com.events.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * OutboxPatternTest — verifies the Transactional Outbox Pattern:
 *
 * 1. OutboxEvent is inserted in the same transaction as the Order
 * 2. OutboxEvent starts with published=false
 * 3. After OutboxRelay.relay() runs, all events are marked published=true
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class OutboxPatternTest {

    @Autowired OrderService orderService;
    @Autowired OutboxEventRepository outboxEventRepository;
    @Autowired OutboxRelay outboxRelay;

    @Test
    @Transactional
    void outboxEvent_createdWithPublishedFalse() {
        orderService.createOrder(new CreateOrderRequest(
                "test@example.com", "Keyboard", 1, new BigDecimal("79.99")));

        List<OutboxEvent> pending = outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();
        assertThat(pending).isNotEmpty();
        assertThat(pending.stream().allMatch(e -> !e.isPublished())).isTrue();
    }

    @Test
    void outboxRelay_marksEventsAsPublished() {
        // Create order (committed — NOT using @Transactional on this test)
        Order order = orderService.createOrder(new CreateOrderRequest(
                "relay@example.com", "Laptop", 2, new BigDecimal("1999.98")));

        List<OutboxEvent> beforeRelay = outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();
        assertThat(beforeRelay).isNotEmpty();

        // Run the relay
        outboxRelay.relay();

        // All events for this order should now be published
        List<OutboxEvent> afterRelay = outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();
        assertThat(afterRelay).isEmpty();
    }

    @Test
    void outboxEvent_containsCorrectAggregateInfo() {
        orderService.createOrder(new CreateOrderRequest(
                "agg@example.com", "Mouse", 3, new BigDecimal("89.97")));

        OutboxEvent event = outboxEventRepository.findAll().stream()
                .filter(e -> "agg@example.com".contains("agg"))
                .filter(e -> "OrderCreated".equals(e.getEventType()))
                .reduce((a, b) -> b).orElseThrow();

        assertThat(event.getAggregateType()).isEqualTo("Order");
        assertThat(event.getAggregateId()).isNotBlank();
        assertThat(event.getPayload()).contains("agg@example.com");
    }

    @Test
    void outboxRelay_onEmptyQueue_doesNotThrow() {
        // Ensure all events are published first
        outboxRelay.relay();

        // Second call on empty queue should be a no-op
        outboxRelay.relay();
        // No exception = pass
    }

    @Test
    void multipleOrders_allOutboxEventsRelayed() {
        orderService.createOrder(new CreateOrderRequest("a@e.com", "Mouse", 1, BigDecimal.TEN));
        orderService.createOrder(new CreateOrderRequest("b@e.com", "Keyboard", 1, BigDecimal.TEN));
        orderService.createOrder(new CreateOrderRequest("c@e.com", "Laptop", 1, BigDecimal.TEN));

        List<OutboxEvent> pending = outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();
        assertThat(pending.size()).isGreaterThanOrEqualTo(3);

        outboxRelay.relay();

        assertThat(outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc()).isEmpty();
    }
}
