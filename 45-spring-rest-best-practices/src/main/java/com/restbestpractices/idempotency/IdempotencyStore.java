package com.restbestpractices.idempotency;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Optional;

/**
 * Idempotency store — caches responses by Idempotency-Key header.
 * In production use Redis with TTL.
 */
@Component
public class IdempotencyStore {

    private final Map<String, Object> store = new ConcurrentHashMap<>();

    public void save(String key, Object response) {
        store.put(key, response);
    }

    public Optional<Object> find(String key) {
        return Optional.ofNullable(store.get(key));
    }

    public boolean contains(String key) {
        return store.containsKey(key);
    }
}
