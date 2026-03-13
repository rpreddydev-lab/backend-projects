package com.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Custom JWT Audit Filter.
 *
 * Demonstrates writing a custom security filter that:
 * - Runs once per request (extends OncePerRequestFilter)
 * - Reads the authenticated principal AFTER JWT validation
 * - Logs who made each request and what HTTP method/path they used
 * - Measures and logs response time
 */
@Component
public class JwtAuditFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuditFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        long start = System.currentTimeMillis();

        filterChain.doFilter(request, response);

        long elapsed = System.currentTimeMillis() - start;

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String principal = (auth != null && auth.isAuthenticated()) ? auth.getName() : "anonymous";

        log.info("[AUDIT] {} {} {} | user={} | status={} | {}ms",
                request.getMethod(),
                request.getRequestURI(),
                request.getQueryString() != null ? "?" + request.getQueryString() : "",
                principal,
                response.getStatus(),
                elapsed);
    }
}
