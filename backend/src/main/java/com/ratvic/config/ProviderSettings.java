package com.ratvic.config;

import java.time.Duration;

/** Credentials and endpoint for a single AI provider. */
public record ProviderSettings(String apiKey, String baseUrl, Duration timeout) {

    public boolean configured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public Duration timeoutOrDefault() {
        return timeout == null ? Duration.ofSeconds(60) : timeout;
    }
}
