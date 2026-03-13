package com.cqrs.cqrs;

/**
 * Marker interface for all Query objects.
 *
 * Queries express intent to READ state without modifying it.
 * A query should be processed by EXACTLY ONE QueryHandler.
 *
 * @param <R> the result type this query returns
 */
public interface Query<R> {
}
