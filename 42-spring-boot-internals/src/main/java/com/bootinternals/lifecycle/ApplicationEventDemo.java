package com.bootinternals.lifecycle;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationEventPublisherAware;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * ApplicationEventDemo — demonstrates the Spring application event system.
 *
 * INTERVIEW KEY POINTS:
 *  1. Spring events decouple producers from consumers (observer pattern).
 *  2. Built-in events: ContextRefreshedEvent, ApplicationReadyEvent,
 *     ApplicationStartedEvent, ContextClosedEvent.
 *  3. Custom events: extend ApplicationEvent or use plain POJOs (Spring 4.2+).
 *  4. @EventListener replaces ApplicationListener<E>.
 *  5. @Async on @EventListener makes handling asynchronous.
 *  6. @TransactionalEventListener fires after transaction commits.
 *  7. ApplicationEventPublisherAware is one of the *Aware interfaces Spring injects.
 */
@Slf4j
@Component
public class ApplicationEventDemo implements ApplicationEventPublisherAware {

    private ApplicationEventPublisher publisher;

    @Override
    public void setApplicationEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
        log.info("[AWARE] ApplicationEventPublisherAware.setApplicationEventPublisher() injected");
    }

    /** Publish a custom domain event */
    public void publishOrderCreated(String orderId) {
        log.info("[EVENT] Publishing OrderCreatedEvent for orderId={}", orderId);
        publisher.publishEvent(new OrderCreatedEvent(this, orderId));
    }

    // ------------------------------------------------------------------
    // Listener on our own custom event
    // ------------------------------------------------------------------

    @EventListener
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("[EVENT] onOrderCreated received — orderId={} (synchronous, same thread)", event.orderId());
    }

    // ------------------------------------------------------------------
    // Custom event POJO (Spring 4.2+: no need to extend ApplicationEvent)
    // ------------------------------------------------------------------

    public record OrderCreatedEvent(Object source, String orderId) {}
}
