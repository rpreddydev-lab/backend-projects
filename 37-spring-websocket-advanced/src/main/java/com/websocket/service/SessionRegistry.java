package com.websocket.service;

import com.websocket.model.UserSession;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory registry that tracks active WebSocket sessions.
 *
 * <p>Used by both the raw WebSocket handler and STOMP session event listener
 * to provide an overview of connected users (e.g., for an admin dashboard).
 */
@Service
public class SessionRegistry {

    private final ConcurrentHashMap<String, UserSession> sessions = new ConcurrentHashMap<>();

    public void register(UserSession session) {
        sessions.put(session.getSessionId(), session);
    }

    public void unregister(String sessionId) {
        sessions.remove(sessionId);
    }

    public void touch(String sessionId) {
        UserSession session = sessions.get(sessionId);
        if (session != null) {
            session.touch();
        }
    }

    public UserSession get(String sessionId) {
        return sessions.get(sessionId);
    }

    public Collection<UserSession> getAll() {
        return Collections.unmodifiableCollection(sessions.values());
    }

    public int count() {
        return sessions.size();
    }

    public boolean isConnected(String username) {
        return sessions.values().stream()
                .anyMatch(s -> username.equals(s.getUsername()));
    }
}
