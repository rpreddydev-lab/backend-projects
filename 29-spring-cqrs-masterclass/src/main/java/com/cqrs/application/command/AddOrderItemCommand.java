package com.cqrs.application.command;

import com.cqrs.cqrs.Command;
import com.cqrs.domain.model.OrderItem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Intent to add an item to a PENDING order. */
public class AddOrderItemCommand implements Command {

    @NotBlank private final String orderId;
    @NotNull  private final OrderItem item;

    public AddOrderItemCommand(String orderId, OrderItem item) {
        this.orderId = orderId;
        this.item    = item;
    }

    public String getOrderId()  { return orderId; }
    public OrderItem getItem()  { return item; }
}
