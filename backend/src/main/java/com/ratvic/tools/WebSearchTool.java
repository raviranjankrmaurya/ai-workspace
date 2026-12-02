package com.ratvic.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratvic.cache.CacheService;
import com.ratvic.config.CacheProperties;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.search.provider.SearchVertical;
import org.springframework.stereotype.Component;

/** Web search through the configured provider. Used by AI Search and by grounded chat. */
@Component
public class WebSearchTool extends AbstractSearchTool {

    public WebSearchTool(SearchProviderRegistry providerRegistry, CacheService cacheService,
                         CacheProperties cacheProperties, ObjectMapper objectMapper) {
        super(providerRegistry, cacheService, cacheProperties, objectMapper);
    }

    @Override
    public String name() {
        return "web_search";
    }

    @Override
    public String displayName() {
        return "Web search";
    }

    @Override
    public String description() {
        return "Search the web through the configured provider and return ranked pages with snippets.";
    }

    @Override
    public ToolCategory category() {
        return ToolCategory.SEARCH;
    }

    @Override
    protected SearchVertical vertical() {
        return SearchVertical.WEB;
    }

    @Override
    protected int defaultResultCount() {
        return 6;
    }

    @Override
    protected String queryDescription() {
        return "What to search for.";
    }
}
