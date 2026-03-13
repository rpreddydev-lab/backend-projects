package com.cqrs.application.handler;

import com.cqrs.application.command.AddOrderItemCommand;
import com.cqrs.cqrs.CommandHandler;
import com.cqrs.domain.event.OrderItemAddedEvent;
import com.cqrs.domain.model.Order;
import com.cqrs.domain.model.OrderItem;
import com.cqrs.domain.repository.OrderRepository;
import com.cqrs.infrastructure.eventstore.EventStore;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
public class AddOrderItemCommandHandler implements CommandHandler<AddOrderItemCommand> {

    private final OrderRepository orderRepository;
    private final EventStore eventStore;
    private final ApplicationEventPublisher eventPublisher;

    public AddOrderItemCommandHandler(OrderRepository orderRepository,
                                       EventStore eventStore,
                                       ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.eventStore      = eventStore;
        this.eventPublisher  = eventPublisher;
    }

    @Override
    public void handle(AddOrderItemCommand command) {
        Order order = orderRepository.findById(command.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + command.getOrderId()));

        OrderItem item = command.getItem();
        order.addItem(item);
        orderRepository.save(order);

        OrderItemAddedEvent event = new OrderItemAddedEvent(
                order.getId(), item.getProductId(), item.getProductName(), item.getQuantity());
        eventStore.append(event, "Order");
        eventPublisher.publishEvent(event);
    }

    @Override
    public Class<AddOrderItemCommand> getCommandType() {
        return AddOrderItemCommand.class;
    }
}
