package com.cqrs.cqrs;

/**
 * QueryHandler — processes a single type of Query and returns a result.
 *
 * Query handlers read from optimized read models (projections / denormalized views).
 * They must NOT modify any state.
 *
 * @param <Q> the Query type
 * @param <R> the result type
 */
public interface QueryHandler<Q extends Query<R>, R> {

    R handle(Q query);

    Class<Q> getQueryType();
}
