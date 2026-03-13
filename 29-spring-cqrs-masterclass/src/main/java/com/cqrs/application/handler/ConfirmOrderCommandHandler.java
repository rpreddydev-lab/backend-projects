package com.cqrs.application.handler;

import com.cqrs.application.command.ConfirmOrderCommand;
import com.cqrs.cqrs.CommandHandler;
import com.cqrs.domain.event.OrderConfirmedEvent;
import com.cqrs.domain.model.Order;
import com.cqrs.domain.repository.OrderRepository;
import com.cqrs.infrastructure.eventstore.EventStore;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
public class ConfirmOrderCommandHandler implements CommandHandler<ConfirmOrderCommand> {

    private final OrderRepository orderRepository;
    private final EventStore eventStore;
    private final ApplicationEventPublisher eventPublisher;

    public ConfirmOrderCommandHandler(OrderRepository orderRepository,
                                       EventStore eventStore,
                                       ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.eventStore      = eventStore;
        this.eventPublisher  = eventPublisher;
    }

    @Override
    public void handle(ConfirmOrderCommand command) {
        Order order = orderRepository.findById(command.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + command.getOrderId()));

        order.confirm();
        orderRepository.save(order);

        OrderConfirmedEvent event = new OrderConfirmedEvent(order.getId(), order.getCustomerId());
        eventStore.append(event, "Order");
        eventPublisher.publishEvent(event);
    }

    @Override
    public Class<ConfirmOrderCommand> getCommandType() {
        return ConfirmOrderCommand.class;
    }
}
