package com.websocket.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.websocket.service.NotificationService;
import com.websocket.service.SessionRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for {@link NotificationController} REST endpoints.
 */
@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private NotificationService notificationService;

    @MockBean
    private SessionRegistry sessionRegistry;

    @Test
    @WithMockUser(roles = "USER")
    void broadcast_returns200() throws Exception {
        when(sessionRegistry.count()).thenReturn(5);

        mockMvc.perform(post("/api/notifications/broadcast")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Test",
                                "message", "Hello",
                                "level", "INFO"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("sent"))
                .andExpect(jsonPath("$.recipients").value(5));

        verify(notificationService).broadcast("Test", "Hello",
                com.websocket.model.Notification.Level.INFO);
    }

    @Test
    @WithMockUser(roles = "USER")
    void notifyUser_returns200() throws Exception {
        mockMvc.perform(post("/api/notifications/user/alice")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Alert",
                                "message", "Check your account",
                                "level", "WARNING"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("sent"))
                .andExpect(jsonPath("$.user").value("alice"));

        verify(notificationService).sendToUser("alice", "Alert", "Check your account",
                com.websocket.model.Notification.Level.WARNING);
    }

    @Test
    @WithMockUser(roles = "USER")
    void sessionCount_returns200() throws Exception {
        when(sessionRegistry.count()).thenReturn(3);

        mockMvc.perform(get("/api/sessions/count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3));
    }

    @Test
    @WithMockUser(roles = "USER")
    void isUserConnected_true() throws Exception {
        when(sessionRegistry.isConnected("alice")).thenReturn(true);

        mockMvc.perform(get("/api/sessions/user/alice/connected"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.connected").value(true));
    }

    @Test
    @WithMockUser(roles = "USER")
    void isUserConnected_false() throws Exception {
        when(sessionRegistry.isConnected("ghost")).thenReturn(false);

        mockMvc.perform(get("/api/sessions/user/ghost/connected"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(false));
    }

    @Test
    void broadcast_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(post("/api/notifications/broadcast")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser
    void broadcast_defaultsLevel_toInfo() throws Exception {
        when(sessionRegistry.count()).thenReturn(1);

        mockMvc.perform(post("/api/notifications/broadcast")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Test",
                                "message", "Hello"))))
                .andExpect(status().isOk());

        verify(notificationService).broadcast("Test", "Hello",
                com.websocket.model.Notification.Level.INFO);
    }
}
