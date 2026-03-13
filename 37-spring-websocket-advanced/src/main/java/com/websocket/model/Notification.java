package com.websocket.model;

import java.time.Instant;

/**
 * A server-push notification sent to a specific user or broadcast to all.
 */
public class Notification {

    public enum Level { INFO, WARNING, ERROR }

    private String id;
    private String title;
    private String message;
    private Level level;
    private String targetUser;   // null → broadcast
    private Instant timestamp;

    public Notification() {
        this.timestamp = Instant.now();
    }

    public Notification(String id, String title, String message, Level level, String targetUser) {
        this.id = id;
        this.title = title;
        this.message = message;
        this.level = level;
        this.targetUser = targetUser;
        this.timestamp = Instant.now();
    }

    // ── Getters & Setters ─────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Level getLevel() { return level; }
    public void setLevel(Level level) { this.level = level; }

    public String getTargetUser() { return targetUser; }
    public void setTargetUser(String targetUser) { this.targetUser = targetUser; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
