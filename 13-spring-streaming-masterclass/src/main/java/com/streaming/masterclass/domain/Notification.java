package com.streaming.masterclass.domain;

import java.time.Instant;

/**
 * A notification pushed to subscribed clients.
 * Used by RSocket fire-and-forget and channel demos.
 */
public class Notification {

    public enum Priority { LOW, NORMAL, HIGH, CRITICAL }

    private String id;
    private String title;
    private String body;
    private Priority priority;
    private String targetUserId;
    private boolean read;
    private Instant createdAt;

    public Notification() {}

    public Notification(String id, String title, String body, Priority priority, String targetUserId) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.priority = priority;
        this.targetUserId = targetUserId;
        this.read = false;
        this.createdAt = Instant.now();
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public String getTargetUserId() { return targetUserId; }
    public void setTargetUserId(String targetUserId) { this.targetUserId = targetUserId; }

    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
