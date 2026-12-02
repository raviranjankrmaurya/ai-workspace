package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@ConfigurationProperties("app.providers")
public record ProvidersProperties(
        ProviderSettings openai,
        ProviderSettings anthropic,
        ProviderSettings google,
        ProviderSettings deepseek,
        ProviderSettings xai,
        ProviderSettings mistral,
        ProviderSettings groq) {

    public Map<String, ProviderSettings> asMap() {
        Map<String, ProviderSettings> map = new LinkedHashMap<>();
        map.put("openai", openai);
        map.put("anthropic", anthropic);
        map.put("google", google);
        map.put("deepseek", deepseek);
        map.put("xai", xai);
        map.put("mistral", mistral);
        map.put("groq", groq);
        return map;
    }

    public ProviderSettings forKey(String key) {
        if (key == null) {
            return null;
        }
        return asMap().get(key.toLowerCase(Locale.ROOT));
    }
}
