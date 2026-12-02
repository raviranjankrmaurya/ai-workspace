package com.ratvic.user.dto;

import com.ratvic.user.UserProviderKey;

import java.time.Instant;

/**
 * @param serverConfigured whether the deployment also has a server-side key for this provider
 */
public record UserKeyResponse(String provider, String hint, boolean configured, boolean serverConfigured,
                              Instant updatedAt, Instant lastUsedAt) {

    public static UserKeyResponse from(String provider, UserProviderKey key, boolean serverConfigured) {
        return new UserKeyResponse(provider, key.getKeyHint(), true, serverConfigured, key.getUpdatedAt(),
                key.getLastUsedAt());
    }
}
