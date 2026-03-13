package com.microservices.notificationservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Notification Service.
 *
 * <p>Consumes {@code OrderEvent} messages from the {@code order-events} Kafka topic
 * published by order-service via Spring Cloud Stream.
 *
 * <p><strong>Spring Cloud Stream — functional model:</strong>
 * Instead of {@code @StreamListener} (deprecated), this service uses
 * plain Spring beans with {@code java.util.function.Consumer<T>} signature.
 * Spring Cloud Stream auto-discovers them and binds them to Kafka topics.
 *
 * <pre>
 * Consumer&lt;OrderEvent&gt; handleOrderEvent   → order-events topic
 * Consumer&lt;OrderEvent&gt; handleOrderCancelled → order-events topic (filtered)
 * </pre>
 */
@SpringBootApplication
@EnableDiscoveryClient
public class NotificationServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
