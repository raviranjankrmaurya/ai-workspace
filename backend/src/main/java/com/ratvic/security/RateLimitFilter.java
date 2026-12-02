package com.ratvic.security;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.config.RateLimitProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final RateLimiter rateLimiter;
    private final RateLimitProperties properties;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(RateLimiter rateLimiter, RateLimitProperties properties, ObjectMapper objectMapper) {
        this.rateLimiter = rateLimiter;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (!properties.enabled()) {
            filterChain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        int limit = limitFor(path);
        if (limit <= 0) {
            filterChain.doFilter(request, response);
            return;
        }
        String bucket = bucketFor(path);
        if (!rateLimiter.tryAcquire(bucket + ":" + callerKey(request, path), limit, WINDOW)) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", "60");
            objectMapper.writeValue(response.getWriter(),
                    ApiResponse.error("RATE_LIMITED", "Too many requests. Please retry shortly."));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private int limitFor(String path) {
        if (path.startsWith("/api/v1/auth/")) {
            return properties.authRequestsPerMinute();
        }
        if (path.startsWith("/api/v1/chat/") || path.startsWith("/api/v1/conversations")) {
            return properties.chatRequestsPerMinute();
        }
        if (path.startsWith("/api/v1/search") || path.startsWith("/api/v1/tools")) {
            return properties.searchRequestsPerMinute();
        }
        return 0;
    }

    private String bucketFor(String path) {
        if (path.startsWith("/api/v1/auth/")) {
            return "auth";
        }
        if (path.startsWith("/api/v1/search") || path.startsWith("/api/v1/tools")) {
            return "search";
        }
        return "chat";
    }

    private String callerKey(HttpServletRequest request, String path) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.id().toString();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
