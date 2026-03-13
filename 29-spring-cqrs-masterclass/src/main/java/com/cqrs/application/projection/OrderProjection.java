package com.cqrs.application.projection;

import com.cqrs.domain.event.*;
import com.cqrs.readmodel.OrderView;
import com.cqrs.readmodel.OrderViewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * OrderProjection — builds and maintains the OrderView read model.
 *
 * This is the "eventually consistent" half of CQRS:
 *   1. A command handler mutates the write model and publishes an event
 *   2. This projection LISTENS to those events (synchronously in this demo)
 *   3. It updates the denormalized OrderView table
 *   4. Queries against OrderView are now always fast (no joins)
 *
 * Projection rebuild:
 *   If the read model is ever corrupted or schema changes, the entire
 *   OrderView table can be dropped and rebuilt by replaying all events
 *   from the EventStore in sequence order.
 *
 * In a production system, @TransactionalEventListener(phase=AFTER_COMMIT)
 * would be used to ensure the projection updates only after the write model
 * transaction commits, achieving true eventual consistency.
 * Here @EventListener is synchronous for simplicity.
 */
@Component
@Transactional
public class OrderProjection {

    private static final Logger log = LoggerFactory.getLogger(OrderProjection.class);

    private final OrderViewRepository orderViewRepository;

    public OrderProjection(OrderViewRepository orderViewRepository) {
        this.orderViewRepository = orderViewRepository;
    }

    @EventListener
    public void on(OrderPlacedEvent event) {
        log.debug("Projection: handling OrderPlacedEvent for {}", event.getOrderId());
        OrderView view = new OrderView(
                event.getOrderId(),
                event.getCustomerId(),
                event.getCustomerEmail(),
                event.getTotalAmount(),
                event.getItems().size());
        orderViewRepository.save(view);
    }

    @EventListener
    public void on(OrderConfirmedEvent event) {
        log.debug("Projection: handling OrderConfirmedEvent for {}", event.getOrderId());
        orderViewRepository.findById(event.getOrderId()).ifPresent(view -> {
            view.markConfirmed();
            orderViewRepository.save(view);
        });
    }

    @EventListener
    public void on(OrderShippedEvent event) {
        log.debug("Projection: handling OrderShippedEvent for {}", event.getOrderId());
        orderViewRepository.findById(event.getOrderId()).ifPresent(view -> {
            view.markShipped(event.getTrackingNumber());
            orderViewRepository.save(view);
        });
    }

    @EventListener
    public void on(OrderCancelledEvent event) {
        log.debug("Projection: handling OrderCancelledEvent for {}", event.getOrderId());
        orderViewRepository.findById(event.getOrderId()).ifPresent(view -> {
            view.markCancelled();
            orderViewRepository.save(view);
        });
    }

    @EventListener
    public void on(OrderItemAddedEvent event) {
        log.debug("Projection: handling OrderItemAddedEvent for {}", event.getOrderId());
        orderViewRepository.findById(event.getOrderId()).ifPresent(view -> {
            view.incrementItemCount();
            orderViewRepository.save(view);
        });
    }
}
