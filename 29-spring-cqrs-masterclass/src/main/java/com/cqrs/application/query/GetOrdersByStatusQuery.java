package com.cqrs.application.query;

import com.cqrs.cqrs.Query;
import com.cqrs.domain.model.OrderStatus;
import com.cqrs.readmodel.OrderView;

import java.util.List;

/** Query for all orders with a given status. */
public class GetOrdersByStatusQuery implements Query<List<OrderView>> {

    private final OrderStatus status;

    public GetOrdersByStatusQuery(OrderStatus status) {
        this.status = status;
    }

    public OrderStatus getStatus() { return status; }
}
