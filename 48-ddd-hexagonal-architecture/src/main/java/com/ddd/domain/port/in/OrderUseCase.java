package com.ddd.domain.port.in;

import com.ddd.domain.model.Order;
import com.ddd.domain.model.OrderItem;

import java.util.List;
import java.util.Optional;

/**
 * Input Port: OrderUseCase.
 *
 * <p>This is the "Driver" or "Primary" port — it defines what the application
 * can do from the outside world's perspective (REST, CLI, etc.).
 * The application service implements this interface.</p>
 */
public interface OrderUseCase {

    /** Create a new order for a customer. */
    Order createOrder(String customerId);

    /** Add an item to an existing order. */
    Order addItem(Long orderId, OrderItem item);

    /** Confirm the order — moves to CONFIRMED. */
    Order confirmOrder(Long orderId);

    /** Cancel the order with a reason. */
    Order cancelOrder(Long orderId, String reason);

    /** Ship a confirmed order. */
    Order shipOrder(Long orderId);

    /** Mark an order as delivered. */
    Order deliverOrder(Long orderId);

    /** Find order by ID. */
    Optional<Order> findById(Long id);

    /** List all orders for a customer. */
    List<Order> findByCustomerId(String customerId);

    /** List all orders. */
    List<Order> findAll();
}
