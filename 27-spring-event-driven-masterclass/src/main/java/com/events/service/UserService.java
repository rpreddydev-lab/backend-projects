package com.events.service;

import com.events.dto.RegisterUserRequest;
import com.events.event.UserRegisteredEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * UserService — simplified in-memory user store (no JPA entity needed here).
 *
 * Publishes {@link UserRegisteredEvent} (a plain POJO) which Spring wraps
 * in a {@code PayloadApplicationEvent} automatically. This demonstrates the
 * modern Spring 4.2+ approach: no need to extend ApplicationEvent.
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final ApplicationEventPublisher eventPublisher;

    // In-memory store keyed by ID
    private final Map<Long, RegisterUserRequest> users = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(1);

    public UserService(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    /**
     * Registers a new user and publishes {@link UserRegisteredEvent}.
     *
     * Because this is NOT inside a @Transactional boundary, sync listeners
     * run immediately in the same thread. This shows the difference from
     * {@link OrderService#createOrder} which uses @TransactionalEventListener.
     */
    public Map<String, Object> register(RegisterUserRequest request) {
        long id = idSequence.getAndIncrement();
        users.put(id, request);
        log.info("User registered: id={}, email={}", id, request.getEmail());

        String fullName = request.getFirstName() + " " + request.getLastName();

        // Publish plain POJO — Spring wraps it automatically
        eventPublisher.publishEvent(new UserRegisteredEvent(id, request.getEmail(), fullName));

        return Map.of("id", id, "email", request.getEmail(), "name", fullName);
    }

    public Map<Long, RegisterUserRequest> getAllUsers() {
        return Map.copyOf(users);
    }
}
