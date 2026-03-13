package com.saga.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.saga.event.OrderCreatedEvent;
import com.saga.model.Order;
import com.saga.model.SagaState;
import com.saga.repository.OrderRepository;
import com.saga.service.OrderSagaOrchestrator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Full saga integration test using an in-memory H2 database and an embedded
 * Kafka broker. No external services required.
 *
 * <p>The test starts a saga via the orchestrator, waits (up to 15 s) for the
 * Kafka consumers to process all steps, then asserts the final saga state.
 */
@SpringBootTest
@EmbeddedKafka(
        partitions = 1,
        topics = {"order-created", "payment-result", "inventory-result",
                  "shipping-result", "order-cancelled"},
        brokerProperties = {"listeners=PLAINTEXT://localhost:${random.port}",
                            "port=0"})
@TestPropertySource(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SagaIntegrationTest {

    @Autowired OrderSagaOrchestrator orchestrator;
    @Autowired OrderRepository       orderRepository;
    @Autowired ObjectMapper          objectMapper;

    // -----------------------------------------------------------------------
    // Happy path: amount 500, qty 5 → COMPLETED
    // -----------------------------------------------------------------------

    @Test
    void fullSaga_happyPath_orderReachesCompleted() {
        Order order = orchestrator.startSaga("CUST-1", "PROD-1", 5, new BigDecimal("500.00"));
        String orderId = order.getId();

        await().atMost(15, TimeUnit.SECONDS)
               .pollInterval(500, TimeUnit.MILLISECONDS)
               .untilAsserted(() -> {
                   Order found = orderRepository.findById(orderId)
                           .orElseThrow(() -> new AssertionError("Order not found"));
                   assertThat(found.getSagaState())
                           .as("Expected COMPLETED but was %s", found.getSagaState())
                           .isEqualTo(SagaState.COMPLETED);
               });
    }

    // -----------------------------------------------------------------------
    // Payment failure: amount > 10 000 → COMPENSATED
    // -----------------------------------------------------------------------

    @Test
    void fullSaga_paymentFailure_orderReachesCompensated() {
        Order order = orchestrator.startSaga("CUST-2", "PROD-2", 1, new BigDecimal("99999.00"));
        String orderId = order.getId();

        await().atMost(15, TimeUnit.SECONDS)
               .pollInterval(500, TimeUnit.MILLISECONDS)
               .untilAsserted(() -> {
                   Order found = orderRepository.findById(orderId)
                           .orElseThrow(() -> new AssertionError("Order not found"));
                   assertThat(found.getSagaState())
                           .as("Expected COMPENSATED but was %s", found.getSagaState())
                           .isEqualTo(SagaState.COMPENSATED);
               });
    }

    // -----------------------------------------------------------------------
    // Inventory failure: qty > 100 → COMPENSATED
    // -----------------------------------------------------------------------

    @Test
    void fullSaga_inventoryFailure_orderReachesCompensated() {
        Order order = orchestrator.startSaga("CUST-3", "PROD-3", 150, new BigDecimal("500.00"));
        String orderId = order.getId();

        await().atMost(15, TimeUnit.SECONDS)
               .pollInterval(500, TimeUnit.MILLISECONDS)
               .untilAsserted(() -> {
                   Order found = orderRepository.findById(orderId)
                           .orElseThrow(() -> new AssertionError("Order not found"));
                   assertThat(found.getSagaState())
                           .as("Expected COMPENSATED but was %s", found.getSagaState())
                           .isEqualTo(SagaState.COMPENSATED);
               });
    }
}
