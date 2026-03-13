package com.redis.masterclass.session;

import jakarta.annotation.Nullable;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

/**
 * SessionService — Concept: Programmatic Session Management
 *
 * Provides a domain-oriented API for reading and writing to the HTTP session,
 * and demonstrates FindByIndexNameSessionRepository for principal-based lookups.
 *
 * Session storage in Redis (set by Spring Session automatically):
 *
 *   HSET masterclass:session:sessions:<sessionId>
 *        creationTime           <epochMillis>
 *        lastAccessedTime       <epochMillis>
 *        maxInactiveInterval    1800
 *        sessionAttr:userId     "user-42"
 *        sessionAttr:role       "ADMIN"
 *        sessionAttr:lastPage   "/dashboard"
 *
 *   Spring Session also writes a principal index for findByPrincipal():
 *   SADD masterclass:session:sessions:index:PRINCIPAL_NAME_INDEX_NAME:user-42  <sessionId>
 *
 * Session security best practices:
 *  1. Rotate the session ID after login to prevent session fixation:
 *       session.invalidate(); session = request.getSession(true);
 *  2. Store only small, serializable attributes — avoid caching large objects
 *  3. Use session.setMaxInactiveInterval() to enforce short timeouts for
 *     sensitive operations (e.g. payment flows: 5 minutes)
 *  4. Invalidate on logout — don't rely on expiry alone
 *  5. Never store passwords or sensitive PII in session attributes
 *
 * FindByIndexNameSessionRepository:
 *  Spring Session's extended repository allows finding ALL active sessions
 *  for a given principal name. This enables:
 *   - "Log out all devices" functionality
 *   - Admin session management dashboards
 *   - Security: invalidate all sessions on password change
 */
@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    /** Standard attribute key for the authenticated user ID. */
    public static final String ATTR_USER_ID    = "userId";
    /** Standard attribute key for the user's role. */
    public static final String ATTR_ROLE       = "role";
    /** Standard attribute key for last visited page. */
    public static final String ATTR_LAST_PAGE  = "lastPage";
    /** Standard attribute key for login timestamp. */
    public static final String ATTR_LOGIN_TIME = "loginTime";

    private final SessionRepository<? extends Session> sessionRepository;

    /**
     * FindByIndexNameSessionRepository is optional — it is only available when
     * using Spring Session's Redis Indexed implementation (not Redisson's).
     * When null, findSessionsByUser() returns an empty map gracefully.
     */
    @Nullable
    private final FindByIndexNameSessionRepository<? extends Session> indexedSessionRepository;

    @SuppressWarnings("unchecked")
    public SessionService(
            SessionRepository<? extends Session> sessionRepository,
            @Nullable FindByIndexNameSessionRepository<? extends Session> indexedSessionRepository) {
        this.sessionRepository = sessionRepository;
        this.indexedSessionRepository = indexedSessionRepository;
    }

    // ── Login / Logout ────────────────────────────────────────────────────────

    /**
     * Record a successful login in the current session.
     *
     * Sets the Spring Session principal index attribute so the session can
     * be found by username via findByPrincipalName().
     */
    public void onLogin(HttpSession session, String userId, String role) {
        // Spring Session uses PRINCIPAL_NAME_INDEX_NAME to build the lookup index
        session.setAttribute(
                FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, userId);
        session.setAttribute(ATTR_USER_ID, userId);
        session.setAttribute(ATTR_ROLE, role);
        session.setAttribute(ATTR_LOGIN_TIME, Instant.now().toString());
        log.info("[SESSION] LOGIN  sessionId={} userId={} role={}", session.getId(), userId, role);
    }

    /**
     * Invalidate the current session on logout.
     * Removes all attributes and deletes the Redis Hash immediately.
     */
    public void onLogout(HttpSession session) {
        String userId = (String) session.getAttribute(ATTR_USER_ID);
        log.info("[SESSION] LOGOUT sessionId={} userId={}", session.getId(), userId);
        session.invalidate();
        // Spring Session fires SessionDeletedEvent → SessionEventListener.onSessionDeleted()
    }

    // ── Attribute helpers ─────────────────────────────────────────────────────

    /** Get the authenticated user ID from session, or null if unauthenticated. */
    public String getUserId(HttpSession session) {
        return (String) session.getAttribute(ATTR_USER_ID);
    }

    /** Get the user's role from session. */
    public String getRole(HttpSession session) {
        return (String) session.getAttribute(ATTR_ROLE);
    }

    /** Update the last-visited page for analytics / deep-link restoration. */
    public void updateLastPage(HttpSession session, String path) {
        session.setAttribute(ATTR_LAST_PAGE, path);
    }

    // ── Principal-based session lookups ──────────────────────────────────────

    /**
     * Find all active sessions for a given user ID.
     *
     * Executes:
     *   SMEMBERS masterclass:session:sessions:index:PRINCIPAL_NAME_INDEX_NAME:<userId>
     *   HGETALL  masterclass:session:sessions:<sessionId>  (for each)
     *
     * Use case: "Log out from all devices" — call invalidateAllSessions() after.
     *
     * @param userId the principal name / user ID
     * @return map of sessionId → Session (all active sessions for this user)
     */
    public Map<String, ? extends Session> findSessionsByUser(String userId) {
        if (indexedSessionRepository == null) {
            log.warn("[SESSION] FindByIndexNameSessionRepository not available " +
                    "(requires Spring Session Redis Indexed, not Redisson session). " +
                    "findSessionsByUser({}) returning empty map.", userId);
            return Collections.emptyMap();
        }
        Map<String, ? extends Session> sessions =
                indexedSessionRepository.findByPrincipalName(userId);
        log.info("[SESSION] FIND_BY_USER userId={} activeSessions={}", userId, sessions.size());
        return sessions;
    }

    /**
     * Invalidate ALL active sessions for a given user.
     * Useful after:
     *  - Password change (security: force re-login on all devices)
     *  - Account suspension
     *  - Admin "force logout" action
     */
    public int invalidateAllSessions(String userId) {
        Map<String, ? extends Session> sessions = findSessionsByUser(userId);
        for (String sessionId : sessions.keySet()) {
            sessionRepository.deleteById(sessionId);
            log.info("[SESSION] FORCE_INVALIDATE sessionId={} userId={}", sessionId, userId);
        }
        return sessions.size();
    }

    /**
     * Get session metadata for admin dashboard display.
     * Returns id, creationTime, lastAccessedTime, and all attribute names.
     */
    public SessionInfo getSessionInfo(HttpSession session) {
        return new SessionInfo(
                session.getId(),
                session.getCreationTime(),
                session.getLastAccessedTime(),
                session.getMaxInactiveInterval(),
                (String) session.getAttribute(ATTR_USER_ID),
                (String) session.getAttribute(ATTR_ROLE)
        );
    }

    /** Lightweight session metadata DTO for dashboard / logging. */
    public record SessionInfo(
            String sessionId,
            long creationTimeMs,
            long lastAccessedMs,
            int maxInactiveIntervalSecs,
            String userId,
            String role
    ) {}
}
