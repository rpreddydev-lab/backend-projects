package com.cloud.masterclass.integration;

import com.cloud.masterclass.config.TestAwsConfig;
import com.cloud.masterclass.dto.OrderDto;
import com.cloud.masterclass.messaging.SnsNotificationService;
import com.cloud.masterclass.messaging.SqsMessageProducer;
import com.cloud.masterclass.model.OrderStatus;
import com.cloud.masterclass.outbox.OutboxEvent;
import com.cloud.masterclass.outbox.OutboxEventRepository;
import com.cloud.masterclass.repository.OrderRepository;
import com.cloud.masterclass.service.OrderService;
import com.cloud.masterclass.storage.S3StorageService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Testcontainers Integration Test — Order create/update flow with a real PostgreSQL database.
 *
 * <p>Spins up a real PostgreSQL container and runs Flyway migrations (V1 + V2).
 * Verifies the full data access layer and transactional outbox pattern.
 *
 * <p>Kafka, SQS, SNS and S3 are mocked out — this test focuses on
 * the DB/Flyway/Outbox layer, not the messaging infrastructure.
 */
@SpringBootTest
@ImportAutoConfiguration(exclude = KafkaAutoConfiguration.class)
@ActiveProfiles("test")
@Testcontainers
@Import(TestAwsConfig.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class OrderIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:15-alpine")
                    .withDatabaseName("cloudmasterclass_test")
                    .withUsername("testuser")
                    .withPassword("testpass");

    /**
     * Override Spring datasource to point at the Testcontainers PostgreSQL instance.
     * Also disable Flyway baseline (fresh DB) and enable Flyway so migrations run.
     */
    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",                postgres::getJdbcUrl);
        registry.add("spring.datasource.username",           postgres::getUsername);
        registry.add("spring.datasource.password",           postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        // Flyway must use the same Postgres URL — otherwise it falls back to
        // the H2 driver configured in application-test.properties
        registry.add("spring.flyway.url",          postgres::getJdbcUrl);
        registry.add("spring.flyway.user",         postgres::getUsername);
        registry.add("spring.flyway.password",     postgres::getPassword);
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled",      () -> "true");
        registry.add("spring.flyway.baseline-on-migrate", () -> "false");
    }

    // Mock out all external AWS/messaging services — this test is DB-layer only
    @MockBean SqsMessageProducer sqsMessageProducer;
    @MockBean SnsNotificationService snsNotificationService;
    @MockBean S3StorageService s3StorageService;

    @Autowired OrderService orderService;
    @Autowired OrderRepository orderRepository;
    @Autowired OutboxEventRepository outboxRepository;

    private static String createdOrderRef;

    @BeforeEach
    void setUpMocks() {
        // SQS returns a fake message ID; S3 and SNS are void — no setup needed
        when(sqsMessageProducer.sendOrderEvent(any())).thenReturn("test-sqs-msg-id");
    }

    // -----------------------------------------------------------------------
    // Test 1: Create order → verify DB row + outbox row written atomically
    // -----------------------------------------------------------------------

    @Test
    @org.junit.jupiter.api.Order(1)
    void createOrder_persistsOrderAndOutboxEvent_atomically() {
        OrderDto.CreateRequest request = new OrderDto.CreateRequest();
        request.setCustomerId("cust-integration-1");
        request.setCustomerEmail("integration@test.com");
        request.setProductName("Integration Widget");
        request.setQuantity(3);
        request.setUnitPrice(new BigDecimal("7.50"));

        OrderDto.Response response = orderService.createOrder(request);

        createdOrderRef = response.getOrderReference();

        // Order is in DB
        assertThat(orderRepository.findByOrderReference(createdOrderRef)).isPresent();

        // Outbox event is in DB (same transaction)
        List<OutboxEvent> outboxEvents = outboxRepository.findPendingEvents();
        assertThat(outboxEvents)
                .anyMatch(e -> e.getAggregateId().equals(createdOrderRef)
                            && "ORDER_CREATED".equals(e.getEventType()));

        // Correct total amount: 3 * 7.50 = 22.50
        assertThat(response.getTotalAmount()).isEqualByComparingTo("22.50");
        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    // -----------------------------------------------------------------------
    // Test 2: Update status → verify new outbox event + DB update
    // -----------------------------------------------------------------------

    @Test
    @org.junit.jupiter.api.Order(2)
    void updateOrderStatus_updatesDbAndWritesOutboxEvent() {
        assertThat(createdOrderRef).isNotNull();
        long outboxCountBefore = outboxRepository.countByStatus(OutboxEvent.Status.PENDING);

        OrderDto.Response response = orderService.updateOrderStatus(createdOrderRef, OrderStatus.CONFIRMED);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.CONFIRMED);

        // One more outbox event for the status change
        long outboxCountAfter = outboxRepository.countByStatus(OutboxEvent.Status.PENDING);
        assertThat(outboxCountAfter).isGreaterThan(outboxCountBefore);

        // The new outbox event is a status change event
        List<OutboxEvent> events = outboxRepository.findPendingEvents();
        assertThat(events)
                .anyMatch(e -> e.getAggregateId().equals(createdOrderRef)
                            && "ORDER_STATUS_CHANGED".equals(e.getEventType()));
    }

    // -----------------------------------------------------------------------
    // Test 3: Validate Flyway schema — indexes exist
    // -----------------------------------------------------------------------

    @Test
    @org.junit.jupiter.api.Order(3)
    void orderRepository_canQueryByStatus() {
        List<com.cloud.masterclass.model.Order> confirmed =
                orderRepository.findByStatus(OrderStatus.CONFIRMED);
        assertThat(confirmed).isNotEmpty();
        assertThat(confirmed).allMatch(o -> o.getStatus() == OrderStatus.CONFIRMED);
    }

    @Test
    @org.junit.jupiter.api.Order(4)
    void orderRepository_canQueryByCustomerId() {
        List<com.cloud.masterclass.model.Order> orders =
                orderRepository.findByCustomerIdOrderByCreatedAtDesc("cust-integration-1");
        assertThat(orders).hasSize(1);
        assertThat(orders.get(0).getProductName()).isEqualTo("Integration Widget");
    }

    // -----------------------------------------------------------------------
    // Test 4: Not-found throws correct exception
    // -----------------------------------------------------------------------

    @Test
    @org.junit.jupiter.api.Order(5)
    void getOrderByReference_throwsOrderNotFoundException_forMissingOrder() {
        assertThatThrownBy(() -> orderService.getOrderByReference("does-not-exist"))
                .isInstanceOf(com.cloud.masterclass.exception.OrderNotFoundException.class)
                .hasMessageContaining("does-not-exist");
    }
}
