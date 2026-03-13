package com.kafka.masterclass.streams;

import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import com.kafka.masterclass.serialization.JsonSerde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kafka Streams Unit Tests using TopologyTestDriver
 *
 * TopologyTestDriver lets you test a Kafka Streams topology WITHOUT
 * a real Kafka broker. It's synchronous and deterministic — ideal for unit tests.
 *
 * Pattern:
 *  1. Build StreamsBuilder with the topology under test
 *  2. Create TopologyTestDriver with the topology + config
 *  3. Create TestInputTopic + TestOutputTopic
 *  4. Pipe records in, read records out, assert
 *
 * This is the recommended way to test Kafka Streams in isolation.
 */
class OrderStreamTopologyTest {

    private TopologyTestDriver testDriver;
    private TestInputTopic<String, OrderEvent>  inputTopic;
    private TestOutputTopic<String, String>     outputTopic;

    private final JsonSerde<OrderEvent> orderSerde = new JsonSerde<>(OrderEvent.class);

    @BeforeEach
    void setUp() {
        // Build the topology inline (mirrors OrderAggregationStream logic)
        StreamsBuilder builder = new StreamsBuilder();

        KStream<String, OrderEvent> stream = builder.stream(
                "orders-test",
                Consumed.with(Serdes.String(), orderSerde));

        // Filter CREATED orders, re-key by customerId, aggregate revenue
        stream
                .filter((key, order) -> order != null
                        && order.getStatus() != null
                        && OrderStatus.CREATED == order.getStatus())
                .selectKey((orderId, order) -> order.getCustomerId())
                .groupByKey(Grouped.with(Serdes.String(), orderSerde))
                .aggregate(
                        () -> 0.0,
                        (customerId, order, total) -> total + (order.getPrice() * order.getQuantity()),
                        Materialized.with(Serdes.String(), Serdes.Double())
                )
                .toStream()
                .mapValues(total -> String.format("{\"totalRevenue\":%.2f}", total))
                .to("order-aggregated-test", Produced.with(Serdes.String(), Serdes.String()));

        Topology topology = builder.build();

        Properties props = new Properties();
        props.put(StreamsConfig.APPLICATION_ID_CONFIG,  "test-streams-topology");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");
        props.put(StreamsConfig.DEFAULT_KEY_SERDE_CLASS_CONFIG,   Serdes.String().getClass());
        props.put(StreamsConfig.DEFAULT_VALUE_SERDE_CLASS_CONFIG, Serdes.String().getClass());

        testDriver  = new TopologyTestDriver(topology, props);
        inputTopic  = testDriver.createInputTopic("orders-test",
                Serdes.String().serializer(), orderSerde.serializer());
        outputTopic = testDriver.createOutputTopic("order-aggregated-test",
                Serdes.String().deserializer(), Serdes.String().deserializer());
    }

    @AfterEach
    void tearDown() {
        testDriver.close();
    }

    @Test
    @DisplayName("Revenue aggregation: single order produces correct total")
    void shouldAggregateRevenueForSingleOrder() {
        // GIVEN
        OrderEvent order = buildOrder("C001", "LAPTOP", 2, 999.99, OrderStatus.CREATED);

        // WHEN
        inputTopic.pipeInput(order.getOrderId(), order);

        // THEN
        assertThat(outputTopic.isEmpty()).isFalse();
        KeyValue<String, String> result = outputTopic.readKeyValue();
        assertThat(result.key).isEqualTo("C001");
        assertThat(result.value).contains("1999.98");
    }

    @Test
    @DisplayName("Revenue aggregation: multiple orders accumulate correctly")
    void shouldAccumulateRevenueAcrossOrders() {
        // GIVEN — C001 places 3 orders
        inputTopic.pipeInput("o1", buildOrder("C001", "LAPTOP", 1, 1000.00, OrderStatus.CREATED));
        inputTopic.pipeInput("o2", buildOrder("C001", "MOUSE",  2,   50.00, OrderStatus.CREATED));
        inputTopic.pipeInput("o3", buildOrder("C001", "TABLET", 1,  500.00, OrderStatus.CREATED));

        // THEN — read all output records; last value for C001 = 1000 + 100 + 500 = 1600
        KeyValue<String, String> last = null;
        while (!outputTopic.isEmpty()) {
            last = outputTopic.readKeyValue();
        }
        assertThat(last).isNotNull();
        assertThat(last.key).isEqualTo("C001");
        assertThat(last.value).contains("1600.00");
    }

    @Test
    @DisplayName("Non-CREATED orders are filtered out and produce no output")
    void shouldFilterNonCreatedOrders() {
        // GIVEN
        OrderEvent cancelled = buildOrder("C002", "PHONE", 1, 799.00, OrderStatus.CANCELLED);
        OrderEvent delivered = buildOrder("C002", "PHONE", 1, 799.00, OrderStatus.DELIVERED);

        // WHEN
        inputTopic.pipeInput(cancelled.getOrderId(), cancelled);
        inputTopic.pipeInput(delivered.getOrderId(), delivered);

        // THEN — no output since both were filtered
        assertThat(outputTopic.isEmpty()).isTrue();
    }

    @Test
    @DisplayName("Different customers get independent aggregations")
    void shouldAggregateRevenuePerCustomerIndependently() {
        // GIVEN
        inputTopic.pipeInput("o1", buildOrder("C001", "LAPTOP", 1, 1000.00, OrderStatus.CREATED));
        inputTopic.pipeInput("o2", buildOrder("C002", "PHONE",  1,  800.00, OrderStatus.CREATED));

        // THEN — two separate output records
        var c001 = outputTopic.readKeyValue();
        var c002 = outputTopic.readKeyValue();

        assertThat(c001.key).isEqualTo("C001");
        assertThat(c001.value).contains("1000.00");
        assertThat(c002.key).isEqualTo("C002");
        assertThat(c002.value).contains("800.00");
    }

    private OrderEvent buildOrder(String customerId, String productId,
                                   int qty, double price, OrderStatus status) {
        return OrderEvent.builder()
                .orderId(UUID.randomUUID().toString())
                .customerId(customerId)
                .productId(productId)
                .quantity(qty)
                .price(price)
                .status(status)
                .build();
    }
}
