package com.websocket.interceptor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for the token-bucket rate limiter.
 */
class RateLimitChannelInterceptorTest {

    private RateLimitChannelInterceptor interceptor;
    private MessageChannel channel;

    @BeforeEach
    void setUp() {
        interceptor = new RateLimitChannelInterceptor();
        channel = mock(MessageChannel.class);
    }

    // ── Token Bucket ──────────────────────────────────────────────────────

    @Test
    void tokenBucket_initiallyFull() {
        RateLimitChannelInterceptor.TokenBucket bucket =
                new RateLimitChannelInterceptor.TokenBucket(5);
        assertThat(bucket.getTokens()).isEqualTo(5);
    }

    @Test
    void tokenBucket_consumesToken() {
        RateLimitChannelInterceptor.TokenBucket bucket =
                new RateLimitChannelInterceptor.TokenBucket(5);
        assertThat(bucket.tryConsume()).isTrue();
        assertThat(bucket.getTokens()).isEqualTo(4);
    }

    @Test
    void tokenBucket_exhausted_returnsFalse() {
        RateLimitChannelInterceptor.TokenBucket bucket =
                new RateLimitChannelInterceptor.TokenBucket(3);
        bucket.tryConsume();
        bucket.tryConsume();
        bucket.tryConsume();
        assertThat(bucket.tryConsume()).isFalse();
    }

    // ── Interceptor ───────────────────────────────────────────────────────

    @Test
    void preSend_nonSendCommand_notRateLimited() {
        Message<?> message = buildMessage(StompCommand.SUBSCRIBE, "session-1");
        // Should pass through even if bucket is empty
        Message<?> result = interceptor.preSend(message, channel);
        assertThat(result).isNotNull();
    }

    @Test
    void preSend_withinLimit_allowsMessage() {
        String sessionId = "session-A";
        Message<?> message = buildMessage(StompCommand.SEND, sessionId);
        // First message should be allowed (capacity = 10)
        Message<?> result = interceptor.preSend(message, channel);
        assertThat(result).isNotNull();
    }

    @Test
    void preSend_exceedsLimit_dropsMessage() {
        String sessionId = "session-B";
        // Exhaust the bucket
        for (int i = 0; i < RateLimitChannelInterceptor.CAPACITY; i++) {
            interceptor.preSend(buildMessage(StompCommand.SEND, sessionId), channel);
        }
        // Next message should be dropped (null returned)
        Message<?> result = interceptor.preSend(buildMessage(StompCommand.SEND, sessionId), channel);
        assertThat(result).isNull();
    }

    @Test
    void preSend_differentSessions_independentBuckets() {
        String sessionA = "session-C";
        String sessionB = "session-D";
        // Exhaust session A
        for (int i = 0; i < RateLimitChannelInterceptor.CAPACITY; i++) {
            interceptor.preSend(buildMessage(StompCommand.SEND, sessionA), channel);
        }
        // Session B should still be allowed
        Message<?> result = interceptor.preSend(buildMessage(StompCommand.SEND, sessionB), channel);
        assertThat(result).isNotNull();
    }

    @Test
    void onSessionDisconnect_cleansBucket() {
        String sessionId = "session-E";
        interceptor.preSend(buildMessage(StompCommand.SEND, sessionId), channel);
        interceptor.onSessionDisconnect(sessionId);
        // After cleanup, bucket is re-created fresh → 10 tokens
        for (int i = 0; i < RateLimitChannelInterceptor.CAPACITY; i++) {
            Message<?> result = interceptor.preSend(buildMessage(StompCommand.SEND, sessionId), channel);
            assertThat(result).isNotNull();
        }
    }

    @Test
    void preSend_noSessionId_passesThrough() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/chat.send/general");
        // no session id set
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
        Message<?> result = interceptor.preSend(message, channel);
        assertThat(result).isNotNull();
    }

    // ── Helper ────────────────────────────────────────────────────────────

    private Message<?> buildMessage(StompCommand command, String sessionId) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId(sessionId);
        accessor.setDestination("/app/chat.send/general");
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
