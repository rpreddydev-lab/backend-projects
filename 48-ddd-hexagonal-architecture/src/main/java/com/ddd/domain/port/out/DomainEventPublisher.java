package com.ddd.domain.port.out;

import com.ddd.domain.event.DomainEvent;

/**
 * Output Port: DomainEventPublisher.
 *
 * <p>Domain layer declares this interface. Infrastructure layer implements it
 * (e.g., using Spring ApplicationEventPublisher or a Kafka producer).</p>
 */
public interface DomainEventPublisher {
    void publish(DomainEvent event);
}
