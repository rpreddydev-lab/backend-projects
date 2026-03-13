package com.oauth2.web;

import com.oauth2.dto.ArticleRequest;
import com.oauth2.dto.ArticleResponse;
import com.oauth2.service.ArticleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;

@RestController
@RequestMapping("/api/articles")
@RequiredArgsConstructor
public class ArticleController {

    private final ArticleService articleService;

    /** Public endpoint — no authentication required. */
    @GetMapping
    public ResponseEntity<List<ArticleResponse>> findAll() {
        return ResponseEntity.ok(articleService.findAll());
    }

    /** Public endpoint. */
    @GetMapping("/{id}")
    public ResponseEntity<ArticleResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(articleService.findById(id));
    }

    /**
     * Protected — requires scope 'articles:read'.
     * Returns articles belonging to the authenticated user.
     */
    @GetMapping("/my")
    public ResponseEntity<List<ArticleResponse>> findMine(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(articleService.findByAuthor(jwt.getSubject()));
    }

    /**
     * Protected — requires scope 'articles:write'.
     * Author is extracted from the JWT 'sub' claim.
     */
    @PostMapping
    public ResponseEntity<ArticleResponse> create(
            @Valid @RequestBody ArticleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(articleService.create(request, jwt.getSubject()));
    }

    /**
     * Protected — requires scope 'articles:write'.
     * Only the original author or a user with ROLE_ADMIN can update.
     */
    @PutMapping("/{id}")
    public ResponseEntity<ArticleResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ArticleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        boolean isAdmin = hasRole(jwt, "ROLE_ADMIN");
        return ResponseEntity.ok(articleService.update(id, request, jwt.getSubject(), isAdmin));
    }

    /**
     * Protected — requires scope 'articles:write'.
     * Only the original author or an admin can delete.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        boolean isAdmin = hasRole(jwt, "ROLE_ADMIN");
        articleService.delete(id, jwt.getSubject(), isAdmin);
        return ResponseEntity.noContent().build();
    }

    private boolean hasRole(Jwt jwt, String role) {
        Object roles = jwt.getClaim("roles");
        if (roles instanceof Collection<?> collection) {
            return collection.contains(role);
        }
        return false;
    }
}
