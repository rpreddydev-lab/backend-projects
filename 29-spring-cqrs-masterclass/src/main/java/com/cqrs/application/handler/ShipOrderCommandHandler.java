package com.cqrs.application.handler;

import com.cqrs.application.command.ShipOrderCommand;
import com.cqrs.cqrs.CommandHandler;
import com.cqrs.domain.event.OrderShippedEvent;
import com.cqrs.domain.model.Order;
import com.cqrs.domain.repository.OrderRepository;
import com.cqrs.infrastructure.eventstore.EventStore;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
public class ShipOrderCommandHandler implements CommandHandler<ShipOrderCommand> {

    private final OrderRepository orderRepository;
    private final EventStore eventStore;
    private final ApplicationEventPublisher eventPublisher;

    public ShipOrderCommandHandler(OrderRepository orderRepository,
                                    EventStore eventStore,
                                    ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.eventStore      = eventStore;
        this.eventPublisher  = eventPublisher;
    }

    @Override
    public void handle(ShipOrderCommand command) {
        Order order = orderRepository.findById(command.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + command.getOrderId()));

        order.ship();
        orderRepository.save(order);

        OrderShippedEvent event = new OrderShippedEvent(order.getId(), command.getTrackingNumber());
        eventStore.append(event, "Order");
        eventPublisher.publishEvent(event);
    }

    @Override
    public Class<ShipOrderCommand> getCommandType() {
        return ShipOrderCommand.class;
    }
}
