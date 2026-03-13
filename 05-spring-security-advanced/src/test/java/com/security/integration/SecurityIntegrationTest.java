package com.security.integration;

import com.security.entity.User;
import com.security.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full integration test — real Spring context, H2, method security wired up.
 *
 * Demonstrates:
 * - httpBasic() post-processor to send real Basic Auth credentials
 * - @WithMockUser for method security @PreAuthorize assertions
 * - Full CRUD user flow with authorization checks
 * - 401 for unauthenticated, 403 for insufficient role
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        // Create test users
        userRepository.save(new User("alice", passwordEncoder.encode("password123"),
                "alice@test.com", Set.of(User.Role.ROLE_USER)));
        userRepository.save(new User("admin", passwordEncoder.encode("admin123"),
                "admin@test.com", Set.of(User.Role.ROLE_ADMIN)));
    }

    // ─── Unauthenticated ──────────────────────────────────────────────────────

    @Test
    void getUsers_noAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createUser_noAuth_returns401() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"username":"x","password":"password123","email":"x@t.com"}
                        """))
                .andExpect(status().isUnauthorized());
    }

    // ─── Role-based authorization ─────────────────────────────────────────────

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void getUsers_asUser_returnsUserList() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void createUser_asUser_returns403() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"username":"new","password":"password123","email":"new@t.com"}
                        """))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void createUser_asAdmin_createsUser() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"username":"newuser","password":"password123","email":"new@test.com"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("newuser"));

        assertThat(userRepository.findByUsername("newuser")).isPresent();
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void deleteUser_asAdmin_removesUser() throws Exception {
        Long aliceId = userRepository.findByUsername("alice").get().getId();

        mockMvc.perform(delete("/api/users/" + aliceId).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(userRepository.findByUsername("alice")).isEmpty();
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void deleteUser_asUser_returns403() throws Exception {
        Long aliceId = userRepository.findByUsername("alice").get().getId();

        mockMvc.perform(delete("/api/users/" + aliceId).with(csrf()))
                .andExpect(status().isForbidden());
    }

    // ─── Role hierarchy ───────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void getUsers_asAdmin_passesUserCheck() throws Exception {
        // ADMIN > MODERATOR > USER — ADMIN should pass hasRole('USER')
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk());
    }

    // ─── /api/auth/me ─────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void authMe_returnsTokenInfo() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.principal").value("alice"));
    }

    @Test
    void authMe_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    // ─── Validation ───────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    void createUser_invalidEmail_returns400() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"username":"x","password":"password123","email":"not-an-email"}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void createUser_shortPassword_returns400() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"username":"x","password":"short","email":"x@t.com"}
                        """))
                .andExpect(status().isBadRequest());
    }
}
