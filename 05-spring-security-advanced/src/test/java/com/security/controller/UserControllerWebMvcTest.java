package com.security.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.security.config.MethodSecurityConfig;
import com.security.dto.UserDto.CreateUserRequest;
import com.security.dto.UserDto.UserResponse;
import com.security.entity.User;
import com.security.filter.JwtAuditFilter;
import com.security.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * @WebMvcTest slice — loads only the web layer, security filter chain, and the controller.
 *
 * Demonstrates:
 * - @WithMockUser to simulate authenticated users without a real JWT
 * - SecurityMockMvcRequestPostProcessors.csrf() for CSRF token in POST requests
 * - Testing authorization rules (403 when wrong role)
 * - MethodSecurityConfig imported to test @PreAuthorize annotations
 */
@WebMvcTest(UserController.class)
@Import({MethodSecurityConfig.class, JwtAuditFilter.class})
class UserControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    // ─── GET /api/users ───────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "USER")
    void getUsers_asUser_returns200() throws Exception {
        UserResponse user = new UserResponse(1L, "alice", "alice@test.com", true,
                Set.of(User.Role.ROLE_USER));
        when(userService.findAll()).thenReturn(List.of(user));

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("alice"));
    }

    @Test
    void getUsers_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    // ─── GET /api/users/me ────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void getMe_returnsCurrentUser() throws Exception {
        UserResponse user = new UserResponse(1L, "alice", "alice@test.com", true,
                Set.of(User.Role.ROLE_USER));
        when(userService.findByUsername("alice")).thenReturn(user);

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    // ─── POST /api/users ──────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    void createUser_asAdmin_returns201() throws Exception {
        CreateUserRequest req = new CreateUserRequest("charlie", "password123",
                "charlie@test.com", Set.of(User.Role.ROLE_USER));
        UserResponse created = new UserResponse(2L, "charlie", "charlie@test.com",
                true, Set.of(User.Role.ROLE_USER));
        when(userService.create(any())).thenReturn(created);

        mockMvc.perform(post("/api/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("charlie"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void createUser_asUser_returns403() throws Exception {
        CreateUserRequest req = new CreateUserRequest("charlie", "password123",
                "charlie@test.com", null);

        mockMvc.perform(post("/api/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    // ─── DELETE /api/users/{id} ───────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    void deleteUser_asAdmin_returns204() throws Exception {
        mockMvc.perform(delete("/api/users/1").with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "MODERATOR")
    void deleteUser_asModerator_returns403() throws Exception {
        mockMvc.perform(delete("/api/users/1").with(csrf()))
                .andExpect(status().isForbidden());
    }

    // ─── Role Hierarchy ───────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    void getUsers_asAdmin_passesUserRoleCheck() throws Exception {
        // ADMIN > MODERATOR > USER hierarchy means ADMIN passes hasRole('USER')
        when(userService.findAll()).thenReturn(List.of());
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "MODERATOR")
    void getUsers_asModerator_passesUserRoleCheck() throws Exception {
        // MODERATOR > USER — should also pass hasRole('USER')
        when(userService.findAll()).thenReturn(List.of());
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk());
    }

    // ─── Input Validation ─────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    void createUser_blankUsername_returns400() throws Exception {
        String badBody = """
                {"username":"","password":"password123","email":"x@test.com"}
                """;
        mockMvc.perform(post("/api/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badBody))
                .andExpect(status().isBadRequest());
    }
}
