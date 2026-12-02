package com.ratvic.provider;

import com.ratvic.common.exception.ProviderNotConfiguredException;
import com.ratvic.user.UserKeyService;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Chooses the credential for a request: the caller's own key (BYOK) when present, otherwise the
 * deployment's server-side key.
 */
@Component
public class ProviderResolver {

    /** Catalog entries for user-defined endpoints are keyed {@code custom:<slug>}. */
    public static final String CUSTOM_PREFIX = "custom:";

    private final ProviderRegistry providerRegistry;
    private final UserKeyService userKeyService;

    public ProviderResolver(ProviderRegistry providerRegistry, UserKeyService userKeyService) {
        this.providerRegistry = providerRegistry;
        this.userKeyService = userKeyService;
    }

    public AiProvider forUser(UUID userId, String providerKey) {
        if (providerKey != null && providerKey.startsWith(CUSTOM_PREFIX)) {
            String slug = providerKey.substring(CUSTOM_PREFIX.length());
            return userKeyService.resolveCustom(userId, slug)
                    .map(credential -> providerRegistry.resolve(slug, credential.apiKey(), credential.baseUrl()))
                    .orElseThrow(() -> new ProviderNotConfiguredException(
                            "This custom provider has no key. Add it in Settings -> API keys."));
        }
        String ownKey = userKeyService.resolveApiKey(userId, providerKey).orElse(null);
        if (ownKey != null) {
            return providerRegistry.resolve(providerKey, ownKey);
        }
        return providerRegistry.require(providerKey);
    }

    /** True when either the server or the user has a credential for this provider. */
    public boolean isAvailable(UUID userId, String providerKey) {
        if (providerKey != null && providerKey.startsWith(CUSTOM_PREFIX)) {
            return userKeyService.hasKey(userId, providerKey.substring(CUSTOM_PREFIX.length()));
        }
        return providerRegistry.isConfigured(providerKey) || userKeyService.hasKey(userId, providerKey);
    }

    public void requireAvailable(UUID userId, String providerKey, String providerName) {
        if (!isAvailable(userId, providerKey)) {
            throw new ProviderNotConfiguredException(
                    "The " + providerName + " provider has no credentials. Add your own API key in Settings -> "
                            + "API keys, or ask the operator to set it on the server.");
        }
    }
}
