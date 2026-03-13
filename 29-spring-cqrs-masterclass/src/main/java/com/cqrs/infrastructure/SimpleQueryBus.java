package com.cqrs.infrastructure;

import com.cqrs.cqrs.Query;
import com.cqrs.cqrs.QueryBus;
import com.cqrs.cqrs.QueryHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SimpleQueryBus — in-process synchronous QueryBus implementation.
 *
 * Discovers all QueryHandler beans at startup and builds a registry
 * keyed by query type. Each query is dispatched to exactly one handler.
 */
@Component
public class SimpleQueryBus implements QueryBus {

    private static final Logger log = LoggerFactory.getLogger(SimpleQueryBus.class);

    private final Map<Class<?>, QueryHandler<Query<Object>, Object>> registry = new HashMap<>();

    @SuppressWarnings({"unchecked", "rawtypes"})
    public SimpleQueryBus(List<QueryHandler> handlers) {
        for (QueryHandler handler : handlers) {
            Class<?> queryType = handler.getQueryType();
            registry.put(queryType, handler);
            log.info("Registered QueryHandler {} for {}", handler.getClass().getSimpleName(), queryType.getSimpleName());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R> R dispatch(Query<R> query) {
        Class<?> type = query.getClass();
        QueryHandler<Query<Object>, Object> handler = registry.get(type);
        if (handler == null) {
            throw new IllegalStateException("No QueryHandler registered for " + type.getSimpleName());
        }
        log.debug("Dispatching {} to {}", type.getSimpleName(), handler.getClass().getSimpleName());
        return (R) handler.handle((Query<Object>) query);
    }
}
