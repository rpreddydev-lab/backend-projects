package com.websocket.service;

import com.websocket.model.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chat service that manages room membership and message history.
 *
 * <p>In production, message history would be persisted; here it is kept
 * in-memory for demonstration purposes.
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final int MAX_HISTORY = 50;

    private final SimpMessagingTemplate messagingTemplate;
    private final Optional<RedisMessagePublisher> redisPublisher;

    /** Room name → last N messages */
    private final Map<String, List<ChatMessage>> roomHistory = new ConcurrentHashMap<>();
    /** Room name → set of usernames */
    private final Map<String, List<String>> roomMembers = new ConcurrentHashMap<>();

    public ChatService(SimpMessagingTemplate messagingTemplate,
                       Optional<RedisMessagePublisher> redisPublisher) {
        this.messagingTemplate = messagingTemplate;
        this.redisPublisher = redisPublisher;
    }

    /**
     * Process an incoming chat message: store in history, broadcast via STOMP,
     * and publish to Redis for cross-instance delivery.
     */
    public void processMessage(ChatMessage message) {
        String room = message.getRoom() != null ? message.getRoom() : "general";
        message.setRoom(room);

        // Store in history
        addToHistory(room, message);

        // Broadcast to STOMP topic
        messagingTemplate.convertAndSend("/topic/chat/" + room, message);

        // Publish to Redis for other instances (only when Redis is available)
        redisPublisher.ifPresent(p -> p.publishChatMessage(message));

        log.info("Chat message processed: room={}, sender={}", room, message.getSender());
    }

    /**
     * Broadcast a join/leave notification to the room.
     */
    public void broadcastPresence(ChatMessage.Type type, String username, String room) {
        ChatMessage msg = new ChatMessage(type, username + (type == ChatMessage.Type.JOIN ? " joined" : " left"), username, room);
        addToHistory(room, msg);
        messagingTemplate.convertAndSend("/topic/chat/" + room, msg);

        if (type == ChatMessage.Type.JOIN) {
            roomMembers.computeIfAbsent(room, r -> Collections.synchronizedList(new ArrayList<>())).add(username);
        } else {
            List<String> members = roomMembers.get(room);
            if (members != null) members.remove(username);
        }
    }

    /**
     * Return the last {@value #MAX_HISTORY} messages for a room.
     */
    public List<ChatMessage> getHistory(String room) {
        return Collections.unmodifiableList(
                roomHistory.getOrDefault(room, Collections.emptyList()));
    }

    /**
     * Return the list of usernames currently in a room.
     */
    public List<String> getMembers(String room) {
        return Collections.unmodifiableList(
                roomMembers.getOrDefault(room, Collections.emptyList()));
    }

    // ── Private helpers ───────────────────────────────────────────────────

    private void addToHistory(String room, ChatMessage message) {
        List<ChatMessage> history = roomHistory.computeIfAbsent(
                room, r -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (history) {
            history.add(message);
            if (history.size() > MAX_HISTORY) {
                history.remove(0);
            }
        }
    }
}
