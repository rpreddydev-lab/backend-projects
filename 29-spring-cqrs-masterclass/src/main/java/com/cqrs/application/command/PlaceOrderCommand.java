package com.cqrs.application.command;

import com.cqrs.cqrs.Command;
import com.cqrs.domain.model.OrderItem;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * PlaceOrderCommand — intent to create a new order.
 *
 * Commands are named with imperative verbs (PlaceOrder, not OrderPlaced).
 * They carry all data needed by the handler to perform the operation.
 * Commands are validated before dispatch (fail fast).
 */
public class PlaceOrderCommand implements Command {

    @NotBlank private final String orderId;
    @NotBlank private final String customerId;
    @Email    private final String customerEmail;
    @NotEmpty private final List<OrderItem> items;

    public PlaceOrderCommand(String orderId, String customerId,
                              String customerEmail, List<OrderItem> items) {
        this.orderId       = orderId;
        this.customerId    = customerId;
        this.customerEmail = customerEmail;
        this.items         = List.copyOf(items);
    }

    public String getOrderId()        { return orderId; }
    public String getCustomerId()     { return customerId; }
    public String getCustomerEmail()  { return customerEmail; }
    public List<OrderItem> getItems() { return items; }
}
