package com.oauth2;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oauth2.config.TestSecurityConfig;
import com.oauth2.dto.ArticleRequest;
import com.oauth2.dto.ArticleResponse;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for the OAuth2 Resource Server / Article API.
 *
 * <p>Demonstrates:</p>
 * <ul>
 *   <li>Public GET endpoints accessible without a token</li>
 *   <li>Protected endpoints require a valid JWT bearer token</li>
 *   <li>Scope-based authorization: {@code SCOPE_articles:read} / {@code SCOPE_articles:write}</li>
 *   <li>Author-based ownership checks (only owner or ROLE_ADMIN can mutate)</li>
 *   <li>Mock JWT via {@code SecurityMockMvcRequestPostProcessors.jwt()} — no live Keycloak needed</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSecurityConfig.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class OAuth2ArticleIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    // IDs created during tests and shared across ordered methods
    private static Long articleId;
    private static Long otherUserArticleId;

    // ──────────────────────────────────────────────────────────────
    // 1. Context loads
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("Application context loads successfully")
    void contextLoads() {
        assertThat(mockMvc).isNotNull();
    }

    // ──────────────────────────────────────────────────────────────
    // 2. Public endpoints — no token required
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("GET /api/articles is public — returns 200 without a token")
    void getAllArticles_withoutToken_returns200() throws Exception {
        mockMvc.perform(get("/api/articles"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // ──────────────────────────────────────────────────────────────
    // 3. Protected endpoints — 401 when no token
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(3)
    @DisplayName("GET /api/articles/my without token returns 401")
    void getMyArticles_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/articles/my"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(4)
    @DisplayName("POST /api/articles without token returns 401")
    void createArticle_withoutToken_returns401() throws Exception {
        ArticleRequest req = new ArticleRequest("Title", "Content");
        mockMvc.perform(post("/api/articles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    // ──────────────────────────────────────────────────────────────
    // 4. Insufficient scope — 403
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(5)
    @DisplayName("POST /api/articles with only articles:read scope returns 403")
    void createArticle_withReadScopeOnly_returns403() throws Exception {
        ArticleRequest req = new ArticleRequest("Title", "Content");
        mockMvc.perform(post("/api/articles")
                        .with(jwt().jwt(j -> j
                                .subject("alice")
                                .claim("scope", "articles:read")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(6)
    @DisplayName("GET /api/articles/my with only articles:write scope returns 403")
    void getMyArticles_withWriteScopeOnly_returns403() throws Exception {
        mockMvc.perform(get("/api/articles/my")
                        .with(jwt().jwt(j -> j
                                .subject("alice")
                                .claim("scope", "articles:write"))))
                .andExpect(status().isForbidden());
    }

    // ──────────────────────────────────────────────────────────────
    // 5. Create article — 201
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(7)
    @DisplayName("POST /api/articles with articles:write scope creates article and returns 201")
    void createArticle_withWriteScope_returns201() throws Exception {
        ArticleRequest req = new ArticleRequest("Spring OAuth2", "JWT resource server tutorial");

        MvcResult result = mockMvc.perform(post("/api/articles")
                        .with(jwt().jwt(j -> j
                                .subject("alice")
                                .claim("scope", "articles:write")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Spring OAuth2"))
                .andExpect(jsonPath("$.authorId").value("alice"))
                .andReturn();

        ArticleResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(), ArticleResponse.class);
        articleId = response.getId();
    }

    @Test
    @Order(8)
    @DisplayName("POST /api/articles creates article for a different author (bob)")
    void createArticle_asBob_storesCorrectAuthorId() throws Exception {
        ArticleRequest req = new ArticleRequest("Bob's Article", "Written by bob");

        MvcResult result = mockMvc.perform(post("/api/articles")
                        .with(jwt().jwt(j -> j
                                .subject("bob")
                                .claim("scope", "articles:write")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorId").value("bob"))
                .andReturn();

        ArticleResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(), ArticleResponse.class);
        otherUserArticleId = response.getId();
    }

    // ──────────────────────────────────────────────────────────────
    // 6. Read my articles
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(9)
    @DisplayName("GET /api/articles/my with articles:read scope returns only caller's articles")
    void getMyArticles_withReadScope_returnsOnlyOwnArticles() throws Exception {
        mockMvc.perform(get("/api/articles/my")
                        .with(jwt().jwt(j -> j
                                .subject("alice")
                                .claim("scope", "articles:read"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].authorId").value(
                        org.hamcrest.Matchers.everyItem(
                                org.hamcrest.Matchers.is("alice"))));
    }

    // ──────────────────────────────────────────────────────────────
    // 7. Update — ownership enforcement
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(10)
    @DisplayName("PUT /api/articles/{id} by owner returns 200")
    void updateArticle_byOwner_returns200() throws Exception {
        ArticleRequest req = new ArticleRequest("Updated Title", "Updated content by alice");

        mockMvc.perform(put("/api/articles/" + articleId)
                        .with(jwt().jwt(j -> j
                                .subject("alice")
                                .claim("scope", "articles:write")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Title"));
    }

    @Test
    @Order(11)
    @DisplayName("PUT /api/articles/{id} by non-owner returns 403")
    void updateArticle_byNonOwner_returns403() throws Exception {
        ArticleRequest req = new ArticleRequest("Stolen Update", "bob tries to update alice's article");

        mockMvc.perform(put("/api/articles/" + articleId)
                        .with(jwt().jwt(j -> j
                                .subject("bob")
                                .claim("scope", "articles:write")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(12)
    @DisplayName("PUT /api/articles/{id} by ROLE_ADMIN returns 200 (admin can update any article)")
    void updateArticle_byAdmin_returns200() throws Exception {
        ArticleRequest req = new ArticleRequest("Admin Override", "Admin updated alice's article");

        mockMvc.perform(put("/api/articles/" + articleId)
                        .with(jwt().jwt(j -> j
                                .subject("admin-user")
                                .claim("scope", "articles:write")
                                .claim("roles", java.util.List.of("ROLE_ADMIN"))))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Admin Override"));
    }

    // ──────────────────────────────────────────────────────────────
    // 8. Delete — ownership enforcement
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(13)
    @DisplayName("DELETE /api/articles/{id} by non-owner returns 403")
    void deleteArticle_byNonOwner_returns403() throws Exception {
        mockMvc.perform(delete("/api/articles/" + articleId)
                        .with(jwt().jwt(j -> j
                                .subject("bob")
                                .claim("scope", "articles:write"))))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(14)
    @DisplayName("DELETE /api/articles/{id} by ROLE_ADMIN returns 204")
    void deleteArticle_byAdmin_returns204() throws Exception {
        mockMvc.perform(delete("/api/articles/" + otherUserArticleId)
                        .with(jwt().jwt(j -> j
                                .subject("admin-user")
                                .claim("scope", "articles:write")
                                .claim("roles", java.util.List.of("ROLE_ADMIN")))))
                .andExpect(status().isNoContent());
    }

    @Test
    @Order(15)
    @DisplayName("DELETE /api/articles/{id} by owner returns 204")
    void deleteArticle_byOwner_returns204() throws Exception {
        mockMvc.perform(delete("/api/articles/" + articleId)
                        .with(jwt().jwt(j -> j
                                .subject("alice")
                                .claim("scope", "articles:write"))))
                .andExpect(status().isNoContent());
    }

    // ──────────────────────────────────────────────────────────────
    // 9. 404 after deletion
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(16)
    @DisplayName("GET /api/articles/{id} after deletion returns 404")
    void getArticle_afterDeletion_returns404() throws Exception {
        mockMvc.perform(get("/api/articles/" + articleId))
                .andExpect(status().isNotFound());
    }
}
