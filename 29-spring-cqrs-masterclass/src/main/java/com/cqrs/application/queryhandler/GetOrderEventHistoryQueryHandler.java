package com.cqrs.application.queryhandler;

import com.cqrs.application.query.GetOrderEventHistoryQuery;
import com.cqrs.cqrs.QueryHandler;
import com.cqrs.infrastructure.eventstore.EventStore;
import com.cqrs.infrastructure.eventstore.StoredEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@Transactional(readOnly = true)
public class GetOrderEventHistoryQueryHandler implements QueryHandler<GetOrderEventHistoryQuery, List<StoredEvent>> {

    private final EventStore eventStore;

    public GetOrderEventHistoryQueryHandler(EventStore eventStore) {
        this.eventStore = eventStore;
    }

    @Override
    public List<StoredEvent> handle(GetOrderEventHistoryQuery query) {
        return eventStore.loadEvents(query.getOrderId());
    }

    @Override
    public Class<GetOrderEventHistoryQuery> getQueryType() {
        return GetOrderEventHistoryQuery.class;
    }
}
