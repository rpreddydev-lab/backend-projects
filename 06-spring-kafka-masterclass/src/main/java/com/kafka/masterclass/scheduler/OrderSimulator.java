package com.kafka.masterclass.scheduler;

import com.kafka.masterclass.dto.CreateOrderRequest;
import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import com.kafka.masterclass.producer.OrderProducer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Order Simulator — Concept: Scheduled Producer / Load Generator
 *
 * Automatically generates order events on a schedule to demonstrate
 * the full produce-consume pipeline without manual REST calls.
 *
 * Patterns shown:
 *  - @Scheduled(fixedRate) — every N ms regardless of execution time
 *  - @Scheduled(fixedDelay) — N ms AFTER previous execution completes
 *  - @Scheduled(cron) — cron expression (e.g., every minute at :00)
 *
 * Production use cases:
 *  - Heartbeat producers (keep topic partition leadership active)
 *  - Retry schedulers (periodically re-publish retry-topic messages)
 *  - Batch publishers (publish accumulated events every N seconds)
 */
@Component
public class OrderSimulator {

    private static final Logger log = LoggerFactory.getLogger(OrderSimulator.class);

    private static final List<String> CUSTOMERS = List.of("C001", "C002", "C003", "C004", "C005");
    private static final List<String> PRODUCTS  = List.of("LAPTOP", "PHONE", "TABLET", "MOUSE", "FLAKY_PRODUCT");
    private static final List<String> REGIONS   = List.of("us-east", "us-west", "eu-central", "ap-south");

    private final OrderProducer   orderProducer;
    private final AtomicLong      counter = new AtomicLong(0);

    @Value("${app.kafka.topics.orders}")
    private String ordersTopic;

    public OrderSimulator(OrderProducer orderProducer) {
        this.orderProducer = orderProducer;
    }

    /**
     * Publish one order every 5 seconds.
     * Rotates through customers and products for variety.
     */
    @Scheduled(fixedRate = 5_000)
    public void simulateOrder() {
        long seq        = counter.incrementAndGet();
        String customer = CUSTOMERS.get((int)(seq % CUSTOMERS.size()));
        String product  = PRODUCTS.get((int)(seq % PRODUCTS.size()));
        String region   = REGIONS.get((int)(seq % REGIONS.size()));

        OrderEvent order = OrderEvent.builder()
                .orderId("SIM-" + seq + "-" + UUID.randomUUID().toString().substring(0, 8))
                .customerId(customer)
                .productId(product)
                .quantity((int)(seq % 5) + 1)
                .price(99.99 + (seq % 10) * 10)
                .status(OrderStatus.CREATED)
                .region(region)
                .correlationId(UUID.randomUUID().toString())
                .build();

        order.getMetadata().put("simulated", "true");
        order.getMetadata().put("seq",       String.valueOf(seq));

        orderProducer.sendOrderAsync(order);
        log.debug("[SIMULATOR] Published simulated order #{}: {}", seq, order.getOrderId());
    }

    /**
     * Every minute, log a summary of simulated traffic.
     */
    @Scheduled(fixedRate = 60_000, initialDelay = 60_000)
    public void logSimulatorStats() {
        log.info("[SIMULATOR] Total simulated orders published: {}", counter.get());
    }
}
