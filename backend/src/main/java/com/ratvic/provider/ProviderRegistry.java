package com.ratvic.provider;

import com.ratvic.common.exception.ProviderNotConfiguredException;
import com.ratvic.config.ProviderSettings;
import com.ratvic.config.ProvidersProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Wires the configured provider adapters. The rest of the application only talks
 * to {@link AiProvider}; no provider SDK or wire format leaks out of this package.
 */
@Component
public class ProviderRegistry {

    private final Map<String, AiProvider> providers = new LinkedHashMap<>();
    private final Map<String, AiProvider> overrides = new ConcurrentHashMap<>();
    private final ProvidersProperties properties;
    private final ObjectMapper objectMapper;

    public ProviderRegistry(ProvidersProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        register(new OpenAiCompatibleProvider("openai", "OpenAI",
                settings(properties.openai()), objectMapper));
        register(new AnthropicProvider(settings(properties.anthropic()), objectMapper));
        register(new GeminiProvider(settings(properties.google()), objectMapper));
        register(new OpenAiCompatibleProvider("deepseek", "DeepSeek",
                settings(properties.deepseek()), objectMapper));
        register(new OpenAiCompatibleProvider("xai", "xAI Grok",
                settings(properties.xai()), objectMapper));
        register(new OpenAiCompatibleProvider("mistral", "Mistral AI",
                settings(properties.mistral()), objectMapper));
        register(new OpenAiCompatibleProvider("groq", "Groq",
                settings(properties.groq()), objectMapper));
    }

    private void register(AiProvider provider) {
        providers.put(provider.key(), provider);
    }

    private ProviderSettings settings(ProviderSettings settings) {
        if (settings != null) {
            return settings;
        }
        return new ProviderSettings(null, "http://localhost", java.time.Duration.ofSeconds(30));
    }

    public AiProvider require(String providerKey) {
        AiProvider provider = providers.get(providerKey == null ? "" : providerKey.toLowerCase(Locale.ROOT));
        if (provider == null) {
            throw new ProviderNotConfiguredException("Unknown AI provider: " + providerKey);
        }
        if (!provider.isConfigured()) {
            throw new ProviderNotConfiguredException(
                    provider.displayName() + " is not configured. Set its API key on the backend to use it.");
        }
        return provider;
    }

    /** True when the provider key is one this build ships an adapter for. */
    public boolean supports(String providerKey) {
        return providers.containsKey(providerKey == null ? "" : providerKey.toLowerCase(Locale.ROOT));
    }

    /**
     * Returns an adapter that uses the caller's own credential (BYOK). Adapters are cached per
     * (provider, key) pair so a user's key does not rebuild an HTTP client on every request.
     */
    public AiProvider resolve(String providerKey, String overrideApiKey) {
        return resolve(providerKey, overrideApiKey, null);
    }

    /** Same as {@link #resolve(String, String)} but against a user-supplied OpenAI-compatible base URL. */
    public AiProvider resolve(String providerKey, String overrideApiKey, String overrideBaseUrl) {
        if (overrideApiKey == null || overrideApiKey.isBlank()) {
            return require(providerKey);
        }
        String provider = providerKey.toLowerCase(Locale.ROOT);
        String cacheKey = provider + ":" + (overrideBaseUrl == null ? "" : overrideBaseUrl)
                + ":" + Integer.toHexString(overrideApiKey.hashCode());
        if (overrides.size() > 500) {
            overrides.clear();
        }
        return overrides.computeIfAbsent(cacheKey, key -> build(provider, overrideApiKey, overrideBaseUrl));
    }

    private AiProvider build(String providerKey, String apiKey, String overrideBaseUrl) {
        ProviderSettings base = properties.forKey(providerKey);
        String baseUrl = overrideBaseUrl != null && !overrideBaseUrl.isBlank()
                ? overrideBaseUrl
                : (base == null ? null : base.baseUrl());
        ProviderSettings settings = new ProviderSettings(apiKey, baseUrl,
                base == null ? java.time.Duration.ofSeconds(60) : base.timeout());
        return switch (providerKey) {
            case "anthropic" -> new AnthropicProvider(settings, objectMapper);
            case "google" -> new GeminiProvider(settings, objectMapper);
            default -> new OpenAiCompatibleProvider(providerKey, displayNameOf(providerKey), settings, objectMapper);
        };
    }

    private String displayNameOf(String providerKey) {
        AiProvider existing = providers.get(providerKey);
        return existing == null ? providerKey : existing.displayName();
    }

    public boolean isConfigured(String providerKey) {
        AiProvider provider = providers.get(providerKey == null ? "" : providerKey.toLowerCase(Locale.ROOT));
        return provider != null && provider.isConfigured();
    }

    public boolean hasAnyConfigured() {
        return providers.values().stream().anyMatch(AiProvider::isConfigured);
    }

    public List<AiProvider> all() {
        return List.copyOf(providers.values());
    }
}
