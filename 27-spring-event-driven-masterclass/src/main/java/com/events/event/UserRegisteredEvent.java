package com.events.event;

/**
 * UserRegisteredEvent — plain POJO event (PayloadApplicationEvent style).
 *
 * Published when a new user registers. Triggers:
 * - Welcome email (EmailNotificationListener)
 * - Audit entry  (AuditListener)
 * - Async push notification (AsyncNotificationListener)
 */
public class UserRegisteredEvent {

    private final Long userId;
    private final String email;
    private final String fullName;

    public UserRegisteredEvent(Long userId, String email, String fullName) {
        this.userId = userId;
        this.email = email;
        this.fullName = fullName;
    }

    public Long getUserId()    { return userId; }
    public String getEmail()   { return email; }
    public String getFullName(){ return fullName; }

    @Override
    public String toString() {
        return "UserRegisteredEvent{userId=" + userId + ", email=" + email + "}";
    }
}
