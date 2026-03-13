package com.kafka.masterclass.model;

import java.time.LocalDateTime;

/**
 * Notification event — demonstrates multi-topic fan-out.
 * Producer writes to 'orders' and 'notifications' in same transaction.
 */
public class NotificationEvent {

    private String notificationId;
    private String userId;
    private NotificationType type;
    private String subject;
    private String body;
    private String referenceId;       // e.g. orderId
    private LocalDateTime createdAt;

    public NotificationEvent() {
        this.createdAt = LocalDateTime.now();
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private final NotificationEvent e = new NotificationEvent();
        public Builder notificationId(String v) { e.notificationId = v; return this; }
        public Builder userId(String v)         { e.userId = v; return this; }
        public Builder type(NotificationType v) { e.type = v; return this; }
        public Builder subject(String v)        { e.subject = v; return this; }
        public Builder body(String v)           { e.body = v; return this; }
        public Builder referenceId(String v)    { e.referenceId = v; return this; }
        public NotificationEvent build()        { return e; }
    }

    public String getNotificationId()             { return notificationId; }
    public void   setNotificationId(String v)     { this.notificationId = v; }
    public String getUserId()                     { return userId; }
    public void   setUserId(String v)             { this.userId = v; }
    public NotificationType getType()             { return type; }
    public void   setType(NotificationType v)     { this.type = v; }
    public String getSubject()                    { return subject; }
    public void   setSubject(String v)            { this.subject = v; }
    public String getBody()                       { return body; }
    public void   setBody(String v)               { this.body = v; }
    public String getReferenceId()                { return referenceId; }
    public void   setReferenceId(String v)        { this.referenceId = v; }
    public LocalDateTime getCreatedAt()           { return createdAt; }
    public void   setCreatedAt(LocalDateTime v)   { this.createdAt = v; }
}
