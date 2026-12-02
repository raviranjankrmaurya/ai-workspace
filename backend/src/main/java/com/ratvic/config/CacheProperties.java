package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.cache")
public record CacheProperties(
        boolean redisEnabled,
        int modelCatalogTtlSeconds,
        int searchResultsTtlSeconds,
        int usageTtlSeconds) {

    public java.time.Duration modelCatalogTtl() {
        return java.time.Duration.ofSeconds(modelCatalogTtlSeconds <= 0 ? 300 : modelCatalogTtlSeconds);
    }

    public java.time.Duration searchResultsTtl() {
        return java.time.Duration.ofSeconds(searchResultsTtlSeconds <= 0 ? 600 : searchResultsTtlSeconds);
    }

    public java.time.Duration usageTtl() {
        return java.time.Duration.ofSeconds(usageTtlSeconds <= 0 ? 30 : usageTtlSeconds);
    }
}
