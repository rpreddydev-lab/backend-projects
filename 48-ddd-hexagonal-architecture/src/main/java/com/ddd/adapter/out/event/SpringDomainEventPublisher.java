package com.ddd.adapter.out.event;

import com.ddd.domain.event.DomainEvent;
import com.ddd.domain.port.out.DomainEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Outbound Adapter: Spring event publisher implementation of DomainEventPublisher.
 *
 * <p>In production, replace with a Kafka producer or transactional outbox writer.
 * The domain doesn't care — it only knows the DomainEventPublisher port.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SpringDomainEventPublisher implements DomainEventPublisher {

    private final ApplicationEventPublisher springPublisher;

    @Override
    public void publish(DomainEvent event) {
        log.info("Publishing domain event: {} at {}", event.eventType(), event.occurredAt());
        springPublisher.publishEvent(event);
    }
}
