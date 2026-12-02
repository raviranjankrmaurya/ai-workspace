package com.ratvic.user.dto;

import com.ratvic.user.UserProviderKey;

import java.time.Instant;

/**
 * @param serverConfigured whether the deployment also has a server-side key for this provider
 * @param custom           true when this is a user-defined OpenAI-compatible endpoint
 */
public record UserKeyResponse(String provider, String hint, boolean configured, boolean serverConfigured,
                              String baseUrl, String model, boolean custom, Instant updatedAt,
                              Instant lastUsedAt) {

    public static UserKeyResponse from(String provider, UserProviderKey key, boolean serverConfigured) {
        boolean custom = key.getBaseUrl() != null && !key.getBaseUrl().isBlank();
        return new UserKeyResponse(provider, key.getKeyHint(), true, serverConfigured, key.getBaseUrl(),
                key.getModelKey(), custom, key.getUpdatedAt(), key.getLastUsedAt());
    }
}
