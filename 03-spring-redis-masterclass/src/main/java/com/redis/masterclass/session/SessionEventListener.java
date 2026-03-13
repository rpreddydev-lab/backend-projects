package com.redis.masterclass.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.session.events.AbstractSessionEvent;
import org.springframework.session.events.SessionCreatedEvent;
import org.springframework.session.events.SessionDeletedEvent;
import org.springframework.session.events.SessionExpiredEvent;
import org.springframework.stereotype.Component;

/**
 * SessionEventListener — Concept: Redis Keyspace Notifications → Session Lifecycle Events
 *
 * Spring Session publishes lifecycle events when sessions are created, deleted,
 * or expire. These events originate from Redis keyspace notifications:
 *
 *   Session created  → {@link SessionCreatedEvent}   (on first session write)
 *   Session deleted  → {@link SessionDeletedEvent}   (on invalidate() / logout)
 *   Session expired  → {@link SessionExpiredEvent}   (on Redis TTL expiry)
 *
 * Redis Keyspace Notification requirement:
 *   Spring Session requires the Redis server to have keyspace notifications enabled:
 *     CONFIG SET notify-keyspace-events Egx
 *   'E' = keyevent events, 'g' = generic (DEL, EXPIRE), 'x' = expired events.
 *
 *   Without this, SessionExpiredEvent is never fired. Spring Session falls back
 *   to a polling mechanism via ZADD/ZRANGEBYSCORE on expiry buckets, which fires
 *   expiry events lazily on the next request.
 *
 * Use cases for session events:
 *  - Audit logging: track login/logout times per user
 *  - Presence tracking: maintain "online users" set in Redis
 *  - Resource cleanup: release locks held by a session (file uploads, reservations)
 *  - Security: alert on unexpected session expiry (session hijacking detection)
 *  - Analytics: measure session duration distribution
 *
 * Thread safety:
 *  Events are dispatched on Spring's event executor. This listener is stateless
 *  and thread-safe. For database writes, use @Transactional or an async queue.
 */
@Component
public class SessionEventListener {

    private static final Logger log = LoggerFactory.getLogger(SessionEventListener.class);

    /**
     * Fired when a new session is created (first setAttribute call or explicit creation).
     * Use to: initialise session metadata, audit login, increment online counter.
     */
    @EventListener
    public void onSessionCreated(SessionCreatedEvent event) {
        String sessionId = event.getSessionId();
        log.info("[SESSION] CREATED  id={} attrs={}", sessionId,
                event.getSession().getAttributeNames());
        // Example: push to online-users ZSet with creation timestamp as score
        // onlineUsersService.markOnline(sessionId, Instant.now().toEpochMilli());
    }

    /**
     * Fired when a session is explicitly invalidated (user logout, session.invalidate()).
     * Use to: audit logout, clean up user-specific resources, release locks.
     */
    @EventListener
    public void onSessionDeleted(SessionDeletedEvent event) {
        String sessionId = event.getSessionId();
        Object userId = getAttributeSafe(event, "userId");
        log.info("[SESSION] DELETED  id={} userId={}", sessionId, userId);
        // Example: remove from online-users set
        // onlineUsersService.markOffline(sessionId);
    }

    /**
     * Fired when a session expires due to Redis TTL (idle timeout reached).
     *
     * Important: this event fires lazily — it requires either:
     *  a) Redis keyspace notifications enabled (CONFIG SET notify-keyspace-events Egx)
     *  b) A subsequent request to trigger Spring Session's expiry cleanup sweep
     *
     * The session attributes are available at event time (Spring Session
     * reads the phantom key before the main session key expires).
     */
    @EventListener
    public void onSessionExpired(SessionExpiredEvent event) {
        String sessionId = event.getSessionId();
        Object userId = getAttributeSafe(event, "userId");
        log.info("[SESSION] EXPIRED  id={} userId={} lastAccessed={}",
                sessionId, userId, event.getSession().getLastAccessedTime());
        // Example: send "your session expired" notification, persist cart to DB
    }

    private Object getAttributeSafe(AbstractSessionEvent event, String attributeName) {
        try {
            return event.getSession().getAttribute(attributeName);
        } catch (Exception e) {
            return null;
        }
    }
}
