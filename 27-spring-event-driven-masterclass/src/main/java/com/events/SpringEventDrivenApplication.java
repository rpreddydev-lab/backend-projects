package com.events;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Event-Driven Masterclass.
 *
 * Demonstrates:
 * - ApplicationEvent + ApplicationEventPublisher (publish/subscribe)
 * - @EventListener (synchronous, ordered with @Order)
 * - @TransactionalEventListener (AFTER_COMMIT / AFTER_ROLLBACK / BEFORE_COMMIT)
 * - @Async event listeners (non-blocking, separate thread pool)
 * - Outbox pattern (persist events in same transaction, relay via scheduler)
 * - @RecordApplicationEvents for test assertions
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
public class SpringEventDrivenApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringEventDrivenApplication.class, args);
    }
}
