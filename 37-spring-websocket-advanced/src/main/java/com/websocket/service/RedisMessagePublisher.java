package com.websocket.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.websocket.config.RedisConfig;
import com.websocket.model.ChatMessage;
import com.websocket.model.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Publishes messages to Redis channels so they are broadcast across all
 * application instances (horizontal scaling).
 *
 * <p>Only created when a {@link RedisConnectionFactory} is available.
 */
@Service
@ConditionalOnBean(RedisConnectionFactory.class)
public class RedisMessagePublisher {

    private static final Logger log = LoggerFactory.getLogger(RedisMessagePublisher.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisMessagePublisher(RedisTemplate<String, Object> redisTemplate,
                                  ObjectMapper redisObjectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = redisObjectMapper;
    }

    /**
     * Publish a chat message to the {@value RedisConfig#CHAT_CHANNEL} channel.
     */
    public void publishChatMessage(ChatMessage message) {
        try {
            String json = objectMapper.writeValueAsString(message);
            redisTemplate.convertAndSend(RedisConfig.CHAT_CHANNEL, json);
            log.debug("Published chat message to Redis: {}", message);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize chat message for Redis", e);
        }
    }

    /**
     * Publish a notification to the {@value RedisConfig#NOTIFICATION_CHANNEL} channel.
     */
    public void publishNotification(Notification notification) {
        try {
            String json = objectMapper.writeValueAsString(notification);
            redisTemplate.convertAndSend(RedisConfig.NOTIFICATION_CHANNEL, json);
            log.debug("Published notification to Redis: {}", notification.getId());
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize notification for Redis", e);
        }
    }
}
