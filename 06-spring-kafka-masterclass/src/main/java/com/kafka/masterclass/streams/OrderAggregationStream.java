package com.kafka.masterclass.streams;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.serialization.JsonSerde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Branched;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KGroupedStream;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.KTable;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.Produced;
import org.apache.kafka.streams.kstream.TimeWindows;
import org.apache.kafka.streams.kstream.Windowed;
import org.apache.kafka.streams.kstream.WindowedSerdes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;

import java.time.Duration;

/**
 * Kafka Streams — Concept: Stream Processing
 *
 * Kafka Streams turns Kafka topics into real-time processing pipelines.
 * No external processing cluster needed — it runs inside your app.
 *
 * Core abstractions:
 *
 *  KStream<K,V>   — unbounded stream of records (one-to-one transformation)
 *  KTable<K,V>    — changelog stream; each record is an UPDATE to a key's value.
 *                   Think of it as a materialized view of the latest value per key.
 *  GlobalKTable   — like KTable but replicated to ALL stream tasks (used for joins
 *                   where one side is a small lookup table).
 *
 * Operations:
 *  filter()       — drop records that don't match a predicate
 *  map()          — transform key and/or value (one-to-one)
 *  flatMap()      — one-to-many transformation
 *  groupByKey()   — group records by key for aggregation
 *  aggregate()    — custom aggregation (sum, count, complex objects)
 *  count()        — count records per key
 *  join()         — join two KStreams or KStream+KTable
 *  windowed ops   — time-windowed aggregations (tumbling, hopping, session)
 *  to()           — write results to an output topic
 *
 * State Stores:
 *  Kafka Streams uses local RocksDB state stores backed by changelog topics.
 *  On restart, state is restored from the changelog (fault tolerance).
 *
 * Processing Guarantees:
 *  exactly_once_v2 — end-to-end exactly-once (configured in application.properties)
 */
@Configuration
@EnableKafkaStreams
public class OrderAggregationStream {

    private static final Logger log = LoggerFactory.getLogger(OrderAggregationStream.class);

    @Value("${app.kafka.topics.orders}")
    private String ordersTopic;

    @Value("${app.kafka.topics.order-aggregated}")
    private String aggregatedTopic;

    private final JsonSerde<OrderEvent> orderSerde = new JsonSerde<>(OrderEvent.class);
    private final ObjectMapper mapper;

    public OrderAggregationStream() {
        this.mapper = new ObjectMapper();
        this.mapper.registerModule(new JavaTimeModule());
    }

    /**
     * Stream 1: Order Revenue Aggregation per Customer
     *
     * orders topic → group by customerId → aggregate total revenue per customer
     *             → output to order-aggregated topic
     *
     * KTable result: customerId → totalRevenue (double as string for simplicity)
     */
    @Bean
    public KStream<String, OrderEvent> orderRevenueAggregation(StreamsBuilder builder) {
        KStream<String, OrderEvent> orderStream = builder.stream(
                ordersTopic,
                Consumed.with(Serdes.String(), orderSerde));

        // Filter only CREATED orders (ignore status updates)
        KStream<String, OrderEvent> createdOrders = orderStream
                .filter((key, order) -> order != null
                        && order.getStatus() != null
                        && order.getStatus().name().equals("CREATED"))
                .peek((key, order) -> log.debug("[STREAMS] Processing order: {}", key));

        // Re-key by customerId (original key is orderId)
        KGroupedStream<String, OrderEvent> groupedByCustomer = createdOrders
                .selectKey((orderId, order) -> order.getCustomerId())
                .groupByKey(Grouped.with(Serdes.String(), orderSerde));

        // Aggregate: running total revenue per customer
        KTable<String, Double> revenueByCustomer = groupedByCustomer
                .aggregate(
                        () -> 0.0,                                          // initializer
                        (customerId, order, currentTotal) ->               // aggregator
                                currentTotal + (order.getPrice() * order.getQuantity()),
                        Materialized.with(Serdes.String(), Serdes.Double()) // state store serde
                );

        // Write aggregated KTable back as a stream to output topic
        revenueByCustomer
                .toStream()
                .peek((customerId, total) ->
                        log.info("[STREAMS] Customer [{}] total revenue: ${:.2f}", customerId, total))
                .mapValues(total -> String.format("{\"totalRevenue\":%.2f}", total))
                .to(aggregatedTopic, Produced.with(Serdes.String(), Serdes.String()));

        return orderStream;
    }

    /**
     * Stream 2: Order Count per Product in a 5-minute Tumbling Window
     *
     * Concept: Windowed Aggregation
     *  - Tumbling window: fixed size, non-overlapping (5 min each)
     *  - Hopping window: fixed size, overlapping (e.g., 5 min window, advance every 1 min)
     *  - Session window: gaps-based (groups events with no more than N ms of inactivity)
     *
     * This shows how many orders per product arrive in each 5-minute bucket.
     */
    @Bean
    public KStream<String, OrderEvent> orderCountByProductWindow(StreamsBuilder builder) {
        JsonSerde<OrderEvent> serde = new JsonSerde<>(OrderEvent.class);

        KStream<String, OrderEvent> stream = builder.stream(
                ordersTopic,
                Consumed.with(Serdes.String(), serde));

        stream
                // Re-key by productId
                .selectKey((orderId, order) -> order != null ? order.getProductId() : "UNKNOWN")
                .groupByKey(Grouped.with(Serdes.String(), serde))
                // Tumbling window of 5 minutes
                .windowedBy(TimeWindows.ofSizeWithNoGrace(Duration.ofMinutes(5)))
                .count(Materialized.as("product-order-count-store"))
                .toStream()
                .peek((windowedKey, count) ->
                        log.debug("[STREAMS-WINDOW] Product [{}] count in window [{}→{}]: {}",
                                windowedKey.key(),
                                windowedKey.window().startTime(),
                                windowedKey.window().endTime(),
                                count));
        // Note: windowed output topic requires WindowedSerde — omitting for brevity
        // In production: serialize Windowed<String> key and write to monitoring topic

        return stream;
    }

    /**
     * Stream 3: Branching — route orders by status to different sub-streams
     *
     * Concept: Stream Branching (split + filter)
     * One input stream → N output streams based on predicates.
     * Each record goes to AT MOST ONE branch (first matching predicate wins).
     */
    @Bean
    public KStream<String, OrderEvent> orderBranchingByStatus(StreamsBuilder builder) {
        JsonSerde<OrderEvent> serde = new JsonSerde<>(OrderEvent.class);

        KStream<String, OrderEvent> stream = builder.stream(
                ordersTopic,
                Consumed.with(Serdes.String(), serde));

        // Split stream into named branches using Branched.withConsumer() for inline processing.
        // Kafka Streams 3.x: withConsumer() processes the branch inline — no need to look up
        // the result map. This avoids the fragile topology-node-name key lookup.
        stream
                .filter((k, v) -> v != null && v.getStatus() != null)
                .split()
                .branch(
                        (key, order) -> "CREATED".equals(order.getStatus().name()),
                        Branched.withConsumer(s ->
                                s.peek((k, v) -> log.debug("[STREAMS-BRANCH] New order: {}", k))))
                .branch(
                        (key, order) -> "CANCELLED".equals(order.getStatus().name()),
                        Branched.withConsumer(s ->
                                s.peek((k, v) -> log.debug("[STREAMS-BRANCH] Cancelled order: {}", k))))
                .branch(
                        (key, order) -> "DELIVERED".equals(order.getStatus().name()),
                        Branched.withConsumer(s ->
                                s.peek((k, v) -> log.debug("[STREAMS-BRANCH] Delivered order: {}", k))))
                .defaultBranch(
                        Branched.withConsumer(s ->
                                s.peek((k, v) -> log.debug("[STREAMS-BRANCH] Other status order: {}", k))));

        return stream;
    }
}
