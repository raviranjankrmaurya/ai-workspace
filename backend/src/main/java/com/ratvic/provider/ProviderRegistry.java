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

/**
 * Wires the configured provider adapters. The rest of the application only talks
 * to {@link AiProvider}; no provider SDK or wire format leaks out of this package.
 */
@Component
public class ProviderRegistry {

    private final Map<String, AiProvider> providers = new LinkedHashMap<>();

    public ProviderRegistry(ProvidersProperties properties, ObjectMapper objectMapper) {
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
