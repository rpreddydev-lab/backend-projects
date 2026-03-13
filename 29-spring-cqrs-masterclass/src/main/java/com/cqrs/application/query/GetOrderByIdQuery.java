package com.cqrs.application.query;

import com.cqrs.cqrs.Query;
import com.cqrs.readmodel.OrderView;

/** Query for a single order by its ID. Returns null if not found. */
public class GetOrderByIdQuery implements Query<OrderView> {

    private final String orderId;

    public GetOrderByIdQuery(String orderId) {
        this.orderId = orderId;
    }

    public String getOrderId() { return orderId; }
}
