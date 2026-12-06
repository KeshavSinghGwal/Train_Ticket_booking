package com.bookbyown.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight in-process sliding-window limiter for sensitive authentication endpoints.
 * For multi-instance deployments replace this with Redis (documented in README).
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private final ObjectMapper objectMapper;
    private final Map<String, Window> counters = new ConcurrentHashMap<>();

    private static final Map<String, Integer> LIMITS = Map.of(
            "/api/auth/login", 10,
            "/api/auth/register", 5,
            "/api/auth/otp/request", 5,
            "/api/auth/otp/verify", 10,
            "/api/auth/forgot-password", 5,
            "/api/auth/reset-password", 5,
            "/api/payments/verify", 30
    );

    public RateLimitFilter(ObjectMapper objectMapper) { this.objectMapper = objectMapper; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Integer limit = LIMITS.get(request.getRequestURI());
        if (limit != null && "POST".equalsIgnoreCase(request.getMethod())) {
            String identity = clientIp(request);
            String key = identity + "|" + request.getRequestURI();
            Window w = counters.compute(key, (k, old) -> {
                Instant now = Instant.now();
                if (old == null || old.resetAt.isBefore(now)) return new Window(1, now.plusSeconds(60));
                old.count++;
                return old;
            });
            if (w.count > limit) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(response.getWriter(), Map.of(
                        "status", 429, "code", "RATE_LIMITED",
                        "message", "Too many attempts. Please try again after a minute.",
                        "timestamp", Instant.now().toString()));
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded != null && !forwarded.isBlank() ? forwarded.split(",")[0].trim()
                : request.getRemoteAddr();
    }

    private static class Window {
        int count;
        final Instant resetAt;
        Window(int count, Instant resetAt) { this.count = count; this.resetAt = resetAt; }
    }
}
