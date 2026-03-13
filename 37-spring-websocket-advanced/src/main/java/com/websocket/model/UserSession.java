package com.websocket.model;

import java.time.Instant;

/**
 * Tracks an active WebSocket session for a user.
 */
public class UserSession {

    private String sessionId;
    private String username;
    private String ipAddress;
    private Instant connectedAt;
    private Instant lastActivityAt;

    public UserSession() {}

    public UserSession(String sessionId, String username, String ipAddress) {
        this.sessionId = sessionId;
        this.username = username;
        this.ipAddress = ipAddress;
        this.connectedAt = Instant.now();
        this.lastActivityAt = Instant.now();
    }

    public void touch() {
        this.lastActivityAt = Instant.now();
    }

    // ── Getters & Setters ─────────────────────────────────────────────────

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public Instant getConnectedAt() { return connectedAt; }
    public void setConnectedAt(Instant connectedAt) { this.connectedAt = connectedAt; }

    public Instant getLastActivityAt() { return lastActivityAt; }
    public void setLastActivityAt(Instant lastActivityAt) { this.lastActivityAt = lastActivityAt; }
}
