package com.cqrs.cqrs;

/**
 * QueryBus — routes a Query to its single registered QueryHandler.
 *
 * The QueryBus is the entry point for the query side of CQRS.
 * It decouples callers from read-model implementations, enabling:
 *   - transparent caching
 *   - read model switching
 *   - response projection mapping
 */
public interface QueryBus {

    /**
     * Dispatch a query to its handler and return the result.
     * Throws IllegalStateException if no handler is registered.
     */
    <R> R dispatch(Query<R> query);
}
