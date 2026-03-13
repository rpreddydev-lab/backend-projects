package com.websocket.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import com.websocket.security.AuthChannelInterceptor;
import com.websocket.interceptor.RateLimitChannelInterceptor;

/**
 * STOMP-over-WebSocket configuration.
 *
 * <ul>
 *   <li>Endpoint: {@code /ws} (raw WebSocket) and {@code /ws-sockjs} (SockJS fallback)</li>
 *   <li>Application destination prefix: {@code /app}</li>
 *   <li>Topic broker: {@code /topic} (broadcast) and {@code /queue} (user-specific)</li>
 *   <li>User destination prefix: {@code /user}</li>
 * </ul>
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final AuthChannelInterceptor authChannelInterceptor;
    private final RateLimitChannelInterceptor rateLimitChannelInterceptor;

    public WebSocketConfig(AuthChannelInterceptor authChannelInterceptor,
                           RateLimitChannelInterceptor rateLimitChannelInterceptor) {
        this.authChannelInterceptor = authChannelInterceptor;
        this.rateLimitChannelInterceptor = rateLimitChannelInterceptor;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Build a scheduler for heartbeat support
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("wss-heartbeat-");
        scheduler.initialize();

        // In-memory simple broker for /topic (broadcast) and /queue (user-targeted)
        registry.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(new long[]{10_000, 10_000})
                .setTaskScheduler(scheduler);
        // Prefix for @MessageMapping methods
        registry.setApplicationDestinationPrefixes("/app");
        // Prefix for SimpMessagingTemplate.convertAndSendToUser()
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Raw WebSocket endpoint (modern browsers)
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*");

        // SockJS fallback endpoint (legacy browsers / proxies)
        registry.addEndpoint("/ws-sockjs")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // Auth interceptor first, then rate limiter
        registration.interceptors(authChannelInterceptor, rateLimitChannelInterceptor);
    }
}
