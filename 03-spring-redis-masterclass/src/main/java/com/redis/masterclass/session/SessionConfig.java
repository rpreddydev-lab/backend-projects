package com.redis.masterclass.session;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;
import org.springframework.session.data.redis.config.annotation.web.http.RedisIndexedHttpSessionConfiguration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * SessionConfig — Concept: Spring Session with Redis Backend
 *
 * Spring Session replaces the default in-memory HttpSession with a Redis-backed
 * implementation. This enables:
 *
 *  1. Horizontal scaling — multiple app instances share session state via Redis.
 *     Any instance can serve any request; no sticky sessions required.
 *
 *  2. Session persistence — sessions survive application restarts.
 *
 *  3. Centralized session management — invalidate sessions globally
 *     (e.g. on password change, suspicious login).
 *
 * How it works:
 *  Each session is stored as a Redis Hash:
 *
 *    HSET masterclass:session:sessions:<sessionId>
 *         lastAccessedTime       1234567890123
 *         maxInactiveInterval    1800
 *         creationTime           1234567890000
 *         sessionAttr:userId     "user-42"
 *         sessionAttr:cart       "{...}"
 *
 *  Spring also maintains an index for principal lookups:
 *    SADD masterclass:session:sessions:index:<principalName> <sessionId>
 *
 *  And registers the session ID in an expiry set for cleanup:
 *    ZADD masterclass:session:expirations:<minuteBucket> <expiresAt> <sessionId>
 *
 * @EnableRedisHttpSession parameters:
 *  maxInactiveIntervalInSeconds — session timeout (default 1800 = 30 min)
 *  redisNamespace               — key prefix (default "spring:session")
 *  flushMode                    — ON_SAVE (default) or IMMEDIATE
 *    ON_SAVE: writes to Redis only when response is committed (batched, efficient)
 *    IMMEDIATE: writes on every setAttribute call (consistent but more I/O)
 *
 * Cookie configuration:
 *  DefaultCookieSerializer controls the SESSION cookie sent to the browser.
 *  Key settings:
 *   - cookieName: change from default "SESSION" to app-specific name
 *   - httpOnly:   true — prevent JavaScript access (XSS protection)
 *   - sameSite:   "Lax" — CSRF protection while supporting normal navigation
 *   - cookiePath: "/" — available to all paths
 */
@Configuration
@EnableRedisHttpSession(
        maxInactiveIntervalInSeconds = 1800,   // 30-minute idle timeout
        redisNamespace = "masterclass:session"  // key prefix in Redis
)
public class SessionConfig {

    /**
     * Customise the SESSION cookie sent to browsers.
     *
     * Production settings:
     *  - Use "Strict" sameSite for APIs that don't need cross-site navigation.
     *  - Set domain only when sharing sessions across subdomains.
     *  - Require HTTPS in production (useSecureCookie = true).
     *  - Keep cookieName consistent across deployments to avoid session loss
     *    on rolling updates (the old SESSION name becomes unrecognised).
     */
    @Bean
    public CookieSerializer cookieSerializer() {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setCookieName("MASTERCLASS_SESSION");   // app-specific cookie name
        serializer.setSameSite("Lax");                      // CSRF protection
        serializer.setCookiePath("/");                      // root path coverage
        // serializer.setUseSecureCookie(true);             // enable for HTTPS in prod
        // serializer.setDomainName(".example.com");        // share across subdomains
        // Note: DefaultCookieSerializer always emits HttpOnly — it is on by default
        // and cannot be disabled, which is the secure default.
        return serializer;
    }
}
