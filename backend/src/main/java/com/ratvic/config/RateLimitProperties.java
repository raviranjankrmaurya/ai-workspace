package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        boolean redisEnabled,
        int authRequestsPerMinute,
        int chatRequestsPerMinute,
        int searchRequestsPerMinute) {
}
