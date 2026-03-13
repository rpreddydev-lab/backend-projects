package com.websocket.interceptor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Token-bucket rate limiter applied to inbound STOMP SEND frames.
 *
 * <p>Each session gets its own bucket:
 * <ul>
 *   <li>Bucket capacity: {@value #CAPACITY} messages</li>
 *   <li>Refill rate: {@value #REFILL_RATE_MS} ms per token</li>
 * </ul>
 *
 * <p>When a session exceeds the rate, the message is silently dropped and a
 * warning is logged. In production you could send a STOMP ERROR frame instead.
 */
@Component
public class RateLimitChannelInterceptor implements ChannelInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RateLimitChannelInterceptor.class);

    static final int CAPACITY = 10;
    static final long REFILL_RATE_MS = 1_000L; // 1 token per second

    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || !StompCommand.SEND.equals(accessor.getCommand())) {
            return message;
        }

        String sessionId = accessor.getSessionId();
        if (sessionId == null) {
            return message;
        }

        TokenBucket bucket = buckets.computeIfAbsent(sessionId, id -> new TokenBucket(CAPACITY));

        if (!bucket.tryConsume()) {
            String user = resolveUser(accessor);
            log.warn("Rate limit exceeded: session={}, user={}", sessionId, user);
            return null; // drop the message
        }

        return message;
    }

    /** Remove the bucket when the session disconnects. */
    public void onSessionDisconnect(String sessionId) {
        buckets.remove(sessionId);
    }

    // ── Token Bucket implementation ───────────────────────────────────────

    static class TokenBucket {
        private final int capacity;
        private final AtomicInteger tokens;
        private final AtomicLong lastRefillTime;

        TokenBucket(int capacity) {
            this.capacity = capacity;
            this.tokens = new AtomicInteger(capacity);
            this.lastRefillTime = new AtomicLong(System.currentTimeMillis());
        }

        boolean tryConsume() {
            refill();
            int current;
            do {
                current = tokens.get();
                if (current <= 0) return false;
            } while (!tokens.compareAndSet(current, current - 1));
            return true;
        }

        private void refill() {
            long now = System.currentTimeMillis();
            long last = lastRefillTime.get();
            long elapsed = now - last;
            int toAdd = (int) (elapsed / REFILL_RATE_MS);
            if (toAdd > 0 && lastRefillTime.compareAndSet(last, last + (long) toAdd * REFILL_RATE_MS)) {
                tokens.updateAndGet(t -> Math.min(capacity, t + toAdd));
            }
        }

        int getTokens() {
            refill();
            return tokens.get();
        }
    }

    private String resolveUser(StompHeaderAccessor accessor) {
        Principal p = accessor.getUser();
        return p != null ? p.getName() : "anonymous";
    }
}
