package com.ratvic.search.provider;

import com.ratvic.common.exception.ProviderNotConfiguredException;
import com.ratvic.config.SearchProperties;
import com.ratvic.config.SearchProvidersProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class SearchProviderRegistry {

    private final Map<String, SearchProvider> providers = new LinkedHashMap<>();
    private final SearchProperties searchProperties;

    public SearchProviderRegistry(SearchProvidersProperties properties, SearchProperties searchProperties,
                                  ObjectMapper objectMapper) {
        this.searchProperties = searchProperties;
        providers.put("tavily", new TavilySearchProvider(settings(properties.tavily()), objectMapper));
        providers.put("brave", new BraveSearchProvider(settings(properties.brave()), objectMapper));
        providers.put("serper", new SerperSearchProvider(settings(properties.serper()), objectMapper));
    }

    private com.ratvic.config.ProviderSettings settings(com.ratvic.config.ProviderSettings settings) {
        return settings == null
                ? new com.ratvic.config.ProviderSettings(null, null, java.time.Duration.ofSeconds(20))
                : settings;
    }

    /** Configured provider named by {@code app.search.provider}, else the first configured one. */
    public SearchProvider requireProvider() {
        String preferred = searchProperties.provider() == null ? "" : searchProperties.provider().toLowerCase(Locale.ROOT);
        SearchProvider provider = providers.get(preferred);
        if (provider != null && provider.isConfigured()) {
            return provider;
        }
        return providers.values().stream()
                .filter(SearchProvider::isConfigured)
                .findFirst()
                .orElseThrow(() -> new ProviderNotConfiguredException(
                        "No web search provider is configured. Set TAVILY_API_KEY, BRAVE_SEARCH_API_KEY "
                                + "or SERPER_API_KEY on the backend to enable AI Search."));
    }

    public List<SearchProvider> all() {
        return List.copyOf(providers.values());
    }
}
