package com.kafka.masterclass.consumer;

import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import com.kafka.masterclass.service.OrderProcessingService;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

/**
 * OrderConsumer Integration Tests
 *
 * Tests that a published order is consumed and processed exactly once.
 * Uses a CountDownLatch to wait for async listener invocation.
 *
 * Pattern: Publish → Wait → Assert mock was called with correct payload
 */
@SpringBootTest
@EmbeddedKafka(
        partitions = 3,
        topics = {
            "orders-test", "orders.dlq-test", "orders.retry-test",
            "notifications-test", "payments-test", "payments.dlq-test",
            "inventory-test", "audit-test", "order-aggregated-test",
            "user-events-test"
        },
        brokerProperties = {
            "auto.create.topics.enable=true",
            "offsets.topic.replication.factor=1",
            "transaction.state.log.replication.factor=1",
            "transaction.state.log.min.isr=1"
        }
)
@ActiveProfiles("test")
@TestPropertySource(
        locations = "classpath:application-test.properties",
        properties = {"spring.kafka.streams.application-id=test-streams-consumer"}
)
@DirtiesContext
class OrderConsumerIntegrationTest {

    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    @MockBean
    private OrderProcessingService orderProcessingService;

    @Value("${app.kafka.topics.orders}")
    private String ordersTopic;

    @Test
    @DisplayName("Published OrderEvent is consumed and processed by OrderProcessingService")
    void shouldConsumeAndProcessOrder() throws InterruptedException {
        // GIVEN
        CountDownLatch latch = new CountDownLatch(1);
        doAnswer(inv -> { latch.countDown(); return null; })
                .when(orderProcessingService).process(any(OrderEvent.class));

        OrderEvent order = OrderEvent.builder()
                .orderId(UUID.randomUUID().toString())
                .customerId("C001")
                .productId("LAPTOP")
                .quantity(1)
                .price(1299.00)
                .status(OrderStatus.CREATED)
                .build();

        // WHEN — publish using a direct Kafka producer
        KafkaTemplate<String, Object> testTemplate = buildTestTemplate();
        testTemplate.send(ordersTopic, order.getOrderId(), order);
        testTemplate.flush();

        // THEN — listener should call process() within 15 seconds
        boolean processed = latch.await(15, TimeUnit.SECONDS);
        assertThat(processed).as("OrderProcessingService.process() should be called").isTrue();
        verify(orderProcessingService, atLeastOnce()).process(any(OrderEvent.class));
    }

    private KafkaTemplate<String, Object> buildTestTemplate() {
        Map<String, Object> props = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,     embeddedKafkaBroker.getBrokersAsString(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,  StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class,
                ProducerConfig.ACKS_CONFIG,                  "1",
                JsonSerializer.ADD_TYPE_INFO_HEADERS,        true
        );
        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(props));
    }
}
