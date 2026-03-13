package com.websocket.model;

import java.time.Instant;

/**
 * Represents a chat message exchanged over STOMP WebSocket.
 */
public class ChatMessage {

    public enum Type { CHAT, JOIN, LEAVE, ERROR }

    private Type type;
    private String content;
    private String sender;
    private String room;
    private Instant timestamp;

    public ChatMessage() {
        this.timestamp = Instant.now();
    }

    public ChatMessage(Type type, String content, String sender, String room) {
        this.type = type;
        this.content = content;
        this.sender = sender;
        this.room = room;
        this.timestamp = Instant.now();
    }

    // ── Getters & Setters ─────────────────────────────────────────────────

    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }

    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    @Override
    public String toString() {
        return "ChatMessage{type=" + type + ", sender='" + sender + "', room='" + room + "', content='" + content + "'}";
    }
}
