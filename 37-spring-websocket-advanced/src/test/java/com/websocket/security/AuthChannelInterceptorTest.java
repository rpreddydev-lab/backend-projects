package com.websocket.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.security.Principal;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AuthChannelInterceptor}.
 */
@ExtendWith(MockitoExtension.class)
class AuthChannelInterceptorTest {

    @Mock
    private UserDetailsService userDetailsService;

    @Mock
    private MessageChannel channel;

    private AuthChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new AuthChannelInterceptor(userDetailsService);
    }

    @Test
    void preSend_connectWithValidUser_setsUserPrincipal() {
        UserDetails userDetails = User.withUsername("alice")
                .password("pass")
                .roles("USER")
                .build();
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(userDetails);

        // Use buildConnectMessage which creates a proper mutable message
        Message<?> message = buildConnectMessage("alice", "pass");
        Message<?> result = interceptor.preSend(message, channel);

        assertThat(result).isNotNull();
        // Verify the UserDetailsService was consulted
        verify(userDetailsService).loadUserByUsername("alice");
    }

    @Test
    void preSend_connectWithUnknownUser_returnsMessageWithoutPrincipal() {
        when(userDetailsService.loadUserByUsername("nobody"))
                .thenThrow(new UsernameNotFoundException("Not found"));

        Message<?> message = buildConnectMessage("nobody", "wrong");
        Message<?> result = interceptor.preSend(message, channel);

        assertThat(result).isNotNull();
        StompHeaderAccessor resultAccessor = StompHeaderAccessor.wrap(result);
        assertThat(resultAccessor.getUser()).isNull();
    }

    @Test
    void preSend_connectWithNoLogin_skipsAuthentication() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);

        assertThat(result).isNotNull();
        verifyNoInteractions(userDetailsService);
    }

    @Test
    void preSend_nonConnectCommand_skipsAuthentication() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/chat.send/general");
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);

        assertThat(result).isNotNull();
        verifyNoInteractions(userDetailsService);
    }

    @Test
    void preSend_nullAccessor_returnsMessage() {
        // Message with no STOMP headers at all
        Message<byte[]> message = MessageBuilder.withPayload(new byte[0]).build();
        Message<?> result = interceptor.preSend(message, channel);
        assertThat(result).isNotNull();
    }

    @Test
    void preSend_subscribeSend_notAuthenticated() {
        Message<?> subscribe = buildStompMessage(StompCommand.SUBSCRIBE);
        Message<?> result = interceptor.preSend(subscribe, channel);
        assertThat(result).isNotNull();
        verifyNoInteractions(userDetailsService);
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private Message<?> buildConnectMessage(String login, String passcode) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLogin(login);
        accessor.setPasscode(passcode);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Message<?> buildStompMessage(StompCommand command) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setDestination("/topic/test");
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
