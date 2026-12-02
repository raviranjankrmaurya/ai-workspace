package com.ratvic.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratvic.cache.CacheService;
import com.ratvic.config.CacheProperties;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.search.provider.SearchVertical;
import org.springframework.stereotype.Component;

/** News search with publication dates where the provider supplies them. */
@Component
public class NewsSearchTool extends AbstractSearchTool {

    public NewsSearchTool(SearchProviderRegistry providerRegistry, CacheService cacheService,
                          CacheProperties cacheProperties, ObjectMapper objectMapper) {
        super(providerRegistry, cacheService, cacheProperties, objectMapper);
    }

    @Override
    public String name() {
        return "news_search";
    }

    @Override
    public String displayName() {
        return "News search";
    }

    @Override
    public String description() {
        return "Search recent news coverage and return headlines with dates and publishers.";
    }

    @Override
    public ToolCategory category() {
        return ToolCategory.SEARCH;
    }

    @Override
    protected SearchVertical vertical() {
        return SearchVertical.NEWS;
    }

    @Override
    protected int defaultResultCount() {
        return 8;
    }

    @Override
    protected String queryDescription() {
        return "The news topic to look up.";
    }
}
