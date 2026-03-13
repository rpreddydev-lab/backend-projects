package com.kafka.masterclass.config;

import com.kafka.masterclass.interceptor.TracingConsumerInterceptor;
import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.PaymentEvent;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Consumer Configuration — Concepts demonstrated:
 *
 *  1. Consumer Groups
 *     group.id identifies the logical subscriber. Kafka distributes topic
 *     partitions evenly among all active consumers in the same group.
 *     Multiple groups each receive all messages independently (pub-sub).
 *
 *  2. Auto-offset-reset = earliest
 *     New consumer groups start from the beginning of the topic.
 *     'latest' means: only consume messages arriving after subscription.
 *
 *  3. enable.auto.commit = false  +  AckMode.MANUAL_IMMEDIATE
 *     Offsets are only committed after the application explicitly calls
 *     Acknowledgment.acknowledge(). Prevents message loss on consumer crash.
 *
 *  4. isolation.level = read_committed
 *     Consumer skips messages from aborted transactions and only reads
 *     messages from committed transactions (pairs with transactional producer).
 *
 *  5. Error Handler + DeadLetterPublishingRecoverer
 *     DefaultErrorHandler retries with ExponentialBackOff. After max retries
 *     the failed record is published to the DLQ topic automatically.
 *
 *  6. Concurrency
 *     containerFactory.setConcurrency(3) starts 3 listener threads.
 *     Max useful value = number of partitions on the topic.
 *
 *  7. Batch Listener
 *     batchFactory processes List<ConsumerRecord> per poll(), improving
 *     throughput for bulk operations.
 *
 *  8. Consumer Interceptor
 *     TracingConsumerInterceptor extracts correlation headers before the
 *     listener method is called — transparent tracing propagation.
 */
@Configuration
@EnableKafka
public class KafkaConsumerConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id}")
    private String defaultGroupId;

    // ── Base consumer properties ─────────────────────────────────────────────

    private Map<String, Object> baseConsumerProps(String groupId) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,          bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG,                   groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,          "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,         false);
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG,           100);
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG,       300_000);
        props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG,         45_000);
        props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG,      3_000);
        props.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG,            1);
        props.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG,          500);
        props.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG,            "read_committed");

        // Interceptor — extracts tracing headers before listener is called
        props.put(ConsumerConfig.INTERCEPTOR_CLASSES_CONFIG,
                TracingConsumerInterceptor.class.getName());

        // ErrorHandlingDeserializer wraps JsonDeserializer so a poison-pill
        // message (malformed JSON) does NOT crash the whole consumer thread.
        // The error is captured and the DefaultErrorHandler routes it to DLQ.
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                ErrorHandlingDeserializer.class);
        props.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS,
                JsonDeserializer.class.getName());
        // NOTE: JsonDeserializer.TRUSTED_PACKAGES and USE_TYPE_INFO_HEADERS are intentionally
        // NOT set here. They are set only in the generic consumerFactory() to avoid the
        // "configured with property setters, or via configuration properties; not both" error
        // that occurs when typed factories (orderConsumerFactory / paymentConsumerFactory)
        // configure JsonDeserializer via constructor AND via properties simultaneously.
        return props;
    }

    // ── Generic consumer factory (default group) ─────────────────────────────

    @Bean("consumerFactory")
    public ConsumerFactory<String, Object> consumerFactory() {
        Map<String, Object> props = new HashMap<>(baseConsumerProps(defaultGroupId));
        // Generic factory configures JsonDeserializer entirely via properties (no constructor)
        props.put(JsonDeserializer.TRUSTED_PACKAGES, "com.kafka.masterclass.*");
        props.put(JsonDeserializer.USE_TYPE_INFO_HEADERS, true);
        return new DefaultKafkaConsumerFactory<>(props);
    }

    // ── Typed consumer factory for OrderEvent ───────────────────────────────

    @Bean("orderConsumerFactory")
    public ConsumerFactory<String, OrderEvent> orderConsumerFactory() {
        Map<String, Object> props = new HashMap<>(baseConsumerProps(defaultGroupId));
        JsonDeserializer<OrderEvent> deser = new JsonDeserializer<>(OrderEvent.class, false);
        deser.addTrustedPackages("*");
        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), deser);
    }

    // ── Typed consumer factory for PaymentEvent ─────────────────────────────

    @Bean("paymentConsumerFactory")
    public ConsumerFactory<String, PaymentEvent> paymentConsumerFactory() {
        Map<String, Object> props = new HashMap<>(baseConsumerProps("payment-processor-group"));
        JsonDeserializer<PaymentEvent> deser = new JsonDeserializer<>(PaymentEvent.class, false);
        deser.addTrustedPackages("*");
        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), deser);
    }

    // ── Error handler with DLQ ────────────────────────────────────────────────

    @Bean
    public CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, Object> kafkaTemplate) {
        // Exponential back-off: 1s → 2s → 4s → 8s → DLQ (max 3 retries)
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(1_000L);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(10_000L);

        // DeadLetterPublishingRecoverer routes failed records to <topic>.DLT by default.
        // We override the destination to our explicit DLQ topic.
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, ex) -> {
                    String dlqTopic = record.topic() + ".dlq";
                    return new org.apache.kafka.common.TopicPartition(dlqTopic, 0);
                });

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        // Do NOT retry on deserialization errors (poison pills go straight to DLQ)
        handler.addNotRetryableExceptions(
                org.springframework.kafka.support.serializer.DeserializationException.class);
        return handler;
    }

    // ── Single-record listener container factory ─────────────────────────────

    @Bean("kafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, Object>
    kafkaListenerContainerFactory(CommonErrorHandler kafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, Object> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        factory.getContainerProperties().setObservationEnabled(true);
        return factory;
    }

    /** Batch factory — processes List<ConsumerRecord> per poll() */
    @Bean("batchKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, Object>
    batchKafkaListenerContainerFactory(CommonErrorHandler kafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, Object> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());
        factory.setBatchListener(true);
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        return factory;
    }

    /** Typed factory for OrderEvent — used by OrderConsumer */
    @Bean("orderListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, OrderEvent>
    orderListenerContainerFactory(CommonErrorHandler kafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, OrderEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(orderConsumerFactory());
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        return factory;
    }

    /** Typed factory for PaymentEvent */
    @Bean("paymentListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, PaymentEvent>
    paymentListenerContainerFactory(CommonErrorHandler kafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, PaymentEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(paymentConsumerFactory());
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        return factory;
    }
}
