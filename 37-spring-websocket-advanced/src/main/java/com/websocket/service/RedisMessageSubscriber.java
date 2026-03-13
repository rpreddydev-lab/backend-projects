package com.websocket.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.websocket.model.ChatMessage;
import com.websocket.model.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Redis message subscriber that receives messages from Redis pub/sub channels
 * and forwards them to STOMP destinations so they reach WebSocket clients.
 *
 * <p>The method names ({@code onChatMessage}, {@code onNotification}) match the
 * {@link org.springframework.data.redis.listener.adapter.MessageListenerAdapter}
 * configuration in {@link com.websocket.config.RedisConfig}.
 */
@Component
public class RedisMessageSubscriber {

    private static final Logger log = LoggerFactory.getLogger(RedisMessageSubscriber.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    public RedisMessageSubscriber(SimpMessagingTemplate messagingTemplate,
                                   ObjectMapper redisObjectMapper) {
        this.messagingTemplate = messagingTemplate;
        this.objectMapper = redisObjectMapper;
    }

    /**
     * Called by Redis listener when a message arrives on the chat channel.
     * Forwards it to the appropriate STOMP topic.
     */
    public void onChatMessage(String messageJson) {
        try {
            ChatMessage msg = objectMapper.readValue(messageJson, ChatMessage.class);
            String destination = "/topic/chat/" + (msg.getRoom() != null ? msg.getRoom() : "general");
            messagingTemplate.convertAndSend(destination, msg);
            log.debug("Forwarded Redis chat message to STOMP: {}", destination);
        } catch (Exception e) {
            log.error("Failed to process Redis chat message: {}", messageJson, e);
        }
    }

    /**
     * Called by Redis listener when a notification arrives.
     * Forwards to user-specific queue or broadcast topic.
     */
    public void onNotification(String notificationJson) {
        try {
            Notification notification = objectMapper.readValue(notificationJson, Notification.class);
            if (notification.getTargetUser() != null) {
                messagingTemplate.convertAndSendToUser(
                        notification.getTargetUser(), "/queue/notifications", notification);
            } else {
                messagingTemplate.convertAndSend("/topic/notifications", notification);
            }
            log.debug("Forwarded Redis notification to STOMP: id={}", notification.getId());
        } catch (Exception e) {
            log.error("Failed to process Redis notification: {}", notificationJson, e);
        }
    }
}
