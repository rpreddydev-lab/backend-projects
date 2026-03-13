package com.streaming.masterclass.domain;

import java.time.Instant;

/**
 * Represents a chat message in the WebSocket chat room.
 * Demonstrates: Sinks.Many multicast hot publisher for WebSocket broadcast.
 */
public class ChatMessage {

    public enum Type { CHAT, JOIN, LEAVE, SYSTEM }

    private Type type;
    private String roomId;
    private String sender;
    private String content;
    private Instant timestamp;

    public ChatMessage() {}

    public ChatMessage(Type type, String roomId, String sender, String content) {
        this.type = type;
        this.roomId = roomId;
        this.sender = sender;
        this.content = content;
        this.timestamp = Instant.now();
    }

    public static ChatMessage chat(String roomId, String sender, String content) {
        return new ChatMessage(Type.CHAT, roomId, sender, content);
    }

    public static ChatMessage join(String roomId, String sender) {
        return new ChatMessage(Type.JOIN, roomId, sender, sender + " joined the room");
    }

    public static ChatMessage leave(String roomId, String sender) {
        return new ChatMessage(Type.LEAVE, roomId, sender, sender + " left the room");
    }

    public static ChatMessage system(String roomId, String content) {
        return new ChatMessage(Type.SYSTEM, roomId, "SYSTEM", content);
    }

    // Getters & Setters
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }

    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }

    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
