package com.chronos.chronos.api;

import com.chronos.chronos.core.ApiKey;
import com.chronos.chronos.persistence.JdbcApiKeyRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

@Component
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    private final JdbcApiKeyRepository keys;
    private final RateLimiter limiter;

    public ApiKeyAuthFilter(JdbcApiKeyRepository keys, RateLimiter limiter) {
        this.keys = keys;
        this.limiter = limiter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String raw = request.getHeader("X-API-Key");
        if (raw == null || raw.isBlank()) {
            json(response, 401, "missing X-API-Key header");
            return;
        }
        Optional<ApiKey> key = keys.findActiveByHash(ApiKeys.sha256Hex(raw));
        if (key.isEmpty()) {
            json(response, 401, "invalid API key");
            return;
        }

        ApiKey k = key.get();
        RateLimiter.Decision d = limiter.check(k.id().toString(), k.rateLimitPerMin());
        response.setHeader("X-RateLimit-Limit", String.valueOf(d.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(d.remaining()));
        if (!d.allowed()) {
            response.setHeader("Retry-After", String.valueOf(d.retryAfterSeconds()));
            json(response, 429, "rate limit exceeded");
            return;
        }

        request.setAttribute("tenant", k.tenant());
        chain.doFilter(request, response);
    }

    private static void json(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}