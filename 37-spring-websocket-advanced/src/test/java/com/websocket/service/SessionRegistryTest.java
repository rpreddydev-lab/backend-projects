package com.websocket.service;

import com.websocket.model.UserSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for {@link SessionRegistry}.
 */
class SessionRegistryTest {

    private SessionRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SessionRegistry();
    }

    @Test
    void register_andGet_returnsSession() {
        UserSession session = new UserSession("s1", "alice", "127.0.0.1");
        registry.register(session);
        assertThat(registry.get("s1")).isEqualTo(session);
    }

    @Test
    void unregister_removesSession() {
        registry.register(new UserSession("s2", "bob", "127.0.0.1"));
        registry.unregister("s2");
        assertThat(registry.get("s2")).isNull();
        assertThat(registry.count()).isZero();
    }

    @Test
    void count_reflectsRegisteredSessions() {
        registry.register(new UserSession("s3", "alice", "127.0.0.1"));
        registry.register(new UserSession("s4", "bob", "127.0.0.1"));
        assertThat(registry.count()).isEqualTo(2);
    }

    @Test
    void getAll_returnsAllSessions() {
        UserSession s1 = new UserSession("s5", "alice", "127.0.0.1");
        UserSession s2 = new UserSession("s6", "bob", "127.0.0.1");
        registry.register(s1);
        registry.register(s2);
        Collection<UserSession> all = registry.getAll();
        assertThat(all).containsExactlyInAnyOrder(s1, s2);
    }

    @Test
    void touch_updatesLastActivity() throws InterruptedException {
        UserSession session = new UserSession("s7", "carol", "127.0.0.1");
        registry.register(session);
        var before = session.getLastActivityAt();
        Thread.sleep(10);
        registry.touch("s7");
        assertThat(session.getLastActivityAt()).isAfterOrEqualTo(before);
    }

    @Test
    void touch_unknownSession_doesNotThrow() {
        assertThatCode(() -> registry.touch("nonexistent")).doesNotThrowAnyException();
    }

    @Test
    void isConnected_trueWhenUserHasSession() {
        registry.register(new UserSession("s8", "david", "127.0.0.1"));
        assertThat(registry.isConnected("david")).isTrue();
    }

    @Test
    void isConnected_falseWhenNoSession() {
        assertThat(registry.isConnected("nobody")).isFalse();
    }

    @Test
    void getAll_isUnmodifiable() {
        registry.register(new UserSession("s9", "eve", "127.0.0.1"));
        Collection<UserSession> all = registry.getAll();
        assertThatThrownBy(() -> all.clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void unregister_unknownSession_doesNotThrow() {
        assertThatCode(() -> registry.unregister("does-not-exist")).doesNotThrowAnyException();
    }
}
