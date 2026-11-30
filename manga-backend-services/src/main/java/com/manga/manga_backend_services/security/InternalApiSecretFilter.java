package com.manga.manga_backend_services.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Bảo vệ các endpoint nội bộ /api/internal/** giữa các microservice bằng shared header X-Internal-Secret.
 */
@Component
public class InternalApiSecretFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Internal-Secret";

    @Value("${app.internal.secret:mangahub-internal-secret-2026}")
    private String expectedSecret;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/api/internal/")) {
            String provided = request.getHeader(HEADER_NAME);
            if (!isValidSecret(provided)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"error\":\"Forbidden\",\"message\":\"Missing or invalid internal service secret.\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean isValidSecret(String provided) {
        if (provided == null || provided.isBlank() || expectedSecret == null || expectedSecret.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                provided.getBytes(StandardCharsets.UTF_8),
                expectedSecret.getBytes(StandardCharsets.UTF_8)
        );
    }
}

