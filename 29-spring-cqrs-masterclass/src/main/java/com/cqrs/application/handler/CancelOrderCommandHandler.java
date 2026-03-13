package com.cqrs.application.handler;

import com.cqrs.application.command.CancelOrderCommand;
import com.cqrs.cqrs.CommandHandler;
import com.cqrs.domain.event.OrderCancelledEvent;
import com.cqrs.domain.model.Order;
import com.cqrs.domain.repository.OrderRepository;
import com.cqrs.infrastructure.eventstore.EventStore;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
public class CancelOrderCommandHandler implements CommandHandler<CancelOrderCommand> {

    private final OrderRepository orderRepository;
    private final EventStore eventStore;
    private final ApplicationEventPublisher eventPublisher;

    public CancelOrderCommandHandler(OrderRepository orderRepository,
                                      EventStore eventStore,
                                      ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.eventStore      = eventStore;
        this.eventPublisher  = eventPublisher;
    }

    @Override
    public void handle(CancelOrderCommand command) {
        Order order = orderRepository.findById(command.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + command.getOrderId()));

        order.cancel(command.getReason());
        orderRepository.save(order);

        OrderCancelledEvent event = new OrderCancelledEvent(
                order.getId(), order.getCustomerId(), command.getReason());
        eventStore.append(event, "Order");
        eventPublisher.publishEvent(event);
    }

    @Override
    public Class<CancelOrderCommand> getCommandType() {
        return CancelOrderCommand.class;
    }
}
