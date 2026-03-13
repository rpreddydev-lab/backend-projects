package com.kafka.masterclass.producer;

import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * OrderProducer Integration Tests
 *
 * Uses @EmbeddedKafka — an in-process Kafka broker for tests.
 * No Docker required. Broker is started fresh per test class.
 *
 * Key testing patterns:
 *  1. KafkaTestUtils.consumerProps() — creates test consumer config
 *  2. EmbeddedKafkaBroker.consumeFromAnEmbeddedTopic() — subscribe test consumer
 *  3. KafkaTestUtils.getRecords() — poll with timeout, fail if nothing arrives
 *  4. Verify: topic, partition, offset, key, headers, payload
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
            "transaction.state.log.replication.factor=1",
            "transaction.state.log.min.isr=1",
            "offsets.topic.replication.factor=1"
        }
)
@ActiveProfiles("test")
@TestPropertySource(
        locations = "classpath:application-test.properties",
        properties = {
            // Unique app-id → unique RocksDB state dir → no lock contention between test contexts
            "spring.kafka.streams.application-id=test-streams-producer"
        }
)
@DirtiesContext
class OrderProducerIntegrationTest {

    @Autowired
    private OrderProducer orderProducer;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    @Value("${app.kafka.topics.orders}")
    private String ordersTopic;

    private Consumer<String, Object> consumer;

    @BeforeEach
    void setUp() {
        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps(
                "test-consumer-group-" + UUID.randomUUID(),
                "true",
                embeddedKafkaBroker
        );
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        // Use 'latest' so the test consumer only sees messages produced after subscription,
        // preventing stale records from other tests from polluting this test's assertions.
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<String, Object>(consumerProps).createConsumer();
        embeddedKafkaBroker.consumeFromAnEmbeddedTopic(consumer, ordersTopic);
    }

    @AfterEach
    void tearDown() {
        consumer.close();
    }

    @Test
    @DisplayName("sendOrderAsync: message arrives on orders topic with correct key")
    void shouldSendOrderAsyncAndArrive() throws Exception {
        // GIVEN
        OrderEvent order = OrderEvent.builder()
                .orderId("TEST-ORDER-001")
                .customerId("C001")
                .productId("LAPTOP")
                .quantity(2)
                .price(999.99)
                .status(OrderStatus.CREATED)
                .correlationId(UUID.randomUUID().toString())
                .build();

        // WHEN
        orderProducer.sendOrderAsync(order).get(); // wait for broker ack

        // THEN — collect all records and find the one we sent.
        // The OrderSimulator background scheduler may also publish SIM-* orders
        // to the same topic, so we search rather than assuming the first record.
        ConsumerRecords<String, Object> records =
                KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(10));

        assertThat(records.count()).isGreaterThanOrEqualTo(1);

        org.apache.kafka.clients.consumer.ConsumerRecord<String, Object> record = null;
        for (var r : records) {
            if ("TEST-ORDER-001".equals(r.key())) {
                record = r;
                break;
            }
        }
        assertThat(record)
                .as("Expected a record with key TEST-ORDER-001 among %d record(s)", records.count())
                .isNotNull();

        assertThat(record.topic()).isEqualTo(ordersTopic);
        assertThat(record.value().toString()).contains("TEST-ORDER-001");

        // Verify audit headers were added by AuditProducerInterceptor
        var correlationHeader = record.headers().lastHeader("correlation-id");
        assertThat(correlationHeader).isNotNull();
        assertThat(new String(correlationHeader.value())).isNotEmpty();

        var producedAtHeader = record.headers().lastHeader("produced-at");
        assertThat(producedAtHeader).isNotNull();
    }

    @Test
    @DisplayName("sendOrderSync: blocks and returns correct partition metadata")
    void shouldSendOrderSyncAndReturnMetadata() {
        // GIVEN
        OrderEvent order = OrderEvent.builder()
                .orderId("SYNC-ORDER-001")
                .customerId("C002")
                .productId("TABLET")
                .quantity(1)
                .price(499.00)
                .status(OrderStatus.CREATED)
                .build();

        // WHEN
        var result = orderProducer.sendOrderSync(order);

        // THEN
        assertThat(result).isNotNull();
        assertThat(result.getRecordMetadata().topic()).isEqualTo(ordersTopic);
        assertThat(result.getRecordMetadata().offset()).isGreaterThanOrEqualTo(0);
        assertThat(result.getRecordMetadata().partition()).isBetween(0, 2);
    }

    @Test
    @DisplayName("sendToPartition: message lands on specified partition")
    void shouldSendToSpecificPartition() throws Exception {
        // GIVEN
        OrderEvent order = OrderEvent.builder()
                .orderId("PARTITION-ORDER-001")
                .customerId("C003")
                .productId("MOUSE")
                .quantity(5)
                .price(29.99)
                .status(OrderStatus.CREATED)
                .build();

        // WHEN — force to partition 2
        orderProducer.sendToPartition(order, 2);
        Thread.sleep(1000); // allow async send to complete

        // THEN — verify partition 2 has the record
        ConsumerRecords<String, Object> records =
                KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(5));
        boolean foundOnPartition2 = false;
        for (var record : records) {
            if (record.partition() == 2 && record.key().equals("PARTITION-ORDER-001")) {
                foundOnPartition2 = true;
                break;
            }
        }
        assertThat(foundOnPartition2).isTrue();
    }

    @Test
    @DisplayName("messageId is unique for each order (idempotency key)")
    void shouldGenerateUniqueMessageIds() {
        OrderEvent o1 = new OrderEvent();
        OrderEvent o2 = new OrderEvent();
        assertThat(o1.getMessageId()).isNotEqualTo(o2.getMessageId());
        assertThat(o1.getMessageId()).isNotBlank();
    }
}
