package com.cqrs.application.handler;

import com.cqrs.application.command.PlaceOrderCommand;
import com.cqrs.cqrs.CommandHandler;
import com.cqrs.domain.event.OrderPlacedEvent;
import com.cqrs.domain.model.Order;
import com.cqrs.domain.repository.OrderRepository;
import com.cqrs.infrastructure.eventstore.EventStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * PlaceOrderCommandHandler — processes PlaceOrderCommand.
 *
 * Demonstrates the standard command handler pattern:
 *   1. Business rule validation (order ID not already taken)
 *   2. Create the aggregate via its factory method
 *   3. Persist the write model
 *   4. Append event to EventStore
 *   5. Publish Spring event so projections can update the read model
 */
@Component
@Transactional
public class PlaceOrderCommandHandler implements CommandHandler<PlaceOrderCommand> {

    private static final Logger log = LoggerFactory.getLogger(PlaceOrderCommandHandler.class);

    private final OrderRepository orderRepository;
    private final EventStore eventStore;
    private final ApplicationEventPublisher eventPublisher;

    public PlaceOrderCommandHandler(OrderRepository orderRepository,
                                     EventStore eventStore,
                                     ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.eventStore      = eventStore;
        this.eventPublisher  = eventPublisher;
    }

    @Override
    public void handle(PlaceOrderCommand command) {
        // 1. Idempotency guard
        if (orderRepository.existsById(command.getOrderId())) {
            throw new IllegalArgumentException("Order already exists: " + command.getOrderId());
        }

        // 2. Create aggregate
        Order order = Order.create(
                command.getOrderId(),
                command.getCustomerId(),
                command.getCustomerEmail(),
                command.getItems());

        // 3. Persist write model
        orderRepository.save(order);
        log.info("Order created: {}", order.getId());

        // 4. Build and store event
        OrderPlacedEvent event = new OrderPlacedEvent(
                order.getId(), order.getCustomerId(), order.getCustomerEmail(),
                order.getItems(), order.getTotalAmount());
        eventStore.append(event, "Order");

        // 5. Publish for projections (synchronous @EventListener)
        eventPublisher.publishEvent(event);
    }

    @Override
    public Class<PlaceOrderCommand> getCommandType() {
        return PlaceOrderCommand.class;
    }
}
