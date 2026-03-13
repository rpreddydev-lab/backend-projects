package com.cqrs.application.query;

import com.cqrs.cqrs.Query;
import com.cqrs.readmodel.OrderView;

import java.util.List;

/** Query for all orders belonging to a specific customer. */
public class GetOrdersByCustomerQuery implements Query<List<OrderView>> {

    private final String customerId;

    public GetOrdersByCustomerQuery(String customerId) {
        this.customerId = customerId;
    }

    public String getCustomerId() { return customerId; }
}
