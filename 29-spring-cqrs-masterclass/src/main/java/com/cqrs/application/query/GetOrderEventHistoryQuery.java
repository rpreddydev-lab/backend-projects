package com.cqrs.application.query;

import com.cqrs.cqrs.Query;
import com.cqrs.infrastructure.eventstore.StoredEvent;

import java.util.List;

/** Query to replay the event history for a specific aggregate. */
public class GetOrderEventHistoryQuery implements Query<List<StoredEvent>> {

    private final String orderId;

    public GetOrderEventHistoryQuery(String orderId) {
        this.orderId = orderId;
    }

    public String getOrderId() { return orderId; }
}
