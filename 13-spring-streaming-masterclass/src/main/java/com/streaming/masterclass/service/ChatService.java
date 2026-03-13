package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.ChatMessage;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chat service backed by Reactor Sinks.
 *
 * Demonstrates:
 *  - Sinks.Many<T> as a hot publisher (multicast)
 *  - REPLAY for late subscribers to receive recent messages
 *  - Per-room sinks with ConcurrentHashMap
 *  - tryEmitNext() + onErrorContinue for non-blocking publish
 */
@Service
public class ChatService {

    /** One multicast sink per room; last 50 messages are replayed to new subscribers. */
    private final Map<String, Sinks.Many<ChatMessage>> roomSinks = new ConcurrentHashMap<>();

    /**
     * Returns a Flux of ChatMessages for the given room.
     * Creates the room sink if it doesn't exist.
     */
    public Flux<ChatMessage> getMessages(String roomId) {
        return getRoomSink(roomId).asFlux();
    }

    /**
     * Publishes a message to a room.
     * Uses tryEmitNext() — non-blocking, returns a Result enum.
     */
    public void sendMessage(ChatMessage message) {
        Sinks.EmitResult result = getRoomSink(message.getRoomId())
                .tryEmitNext(message);

        if (result.isFailure()) {
            // In production: log + dead-letter; for demo we just skip
            System.err.println("Failed to emit message to room "
                    + message.getRoomId() + ": " + result);
        }
    }

    /** Convenience: broadcast a join event. */
    public void join(String roomId, String username) {
        sendMessage(ChatMessage.join(roomId, username));
    }

    /** Convenience: broadcast a leave event. */
    public void leave(String roomId, String username) {
        sendMessage(ChatMessage.leave(roomId, username));
    }

    /** How many rooms are active. */
    public int getActiveRoomCount() {
        return roomSinks.size();
    }

    private Sinks.Many<ChatMessage> getRoomSink(String roomId) {
        return roomSinks.computeIfAbsent(roomId, id ->
                Sinks.many().replay().limit(50));
    }
}
