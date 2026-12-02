package com.ratvic.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratvic.cache.CacheService;
import com.ratvic.config.CacheProperties;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.search.provider.SearchVertical;
import org.springframework.stereotype.Component;

/** Image search. Returns thumbnail and full-size media URLs for the in-chat image viewer. */
@Component
public class ImageSearchTool extends AbstractSearchTool {

    public ImageSearchTool(SearchProviderRegistry providerRegistry, CacheService cacheService,
                           CacheProperties cacheProperties, ObjectMapper objectMapper) {
        super(providerRegistry, cacheService, cacheProperties, objectMapper);
    }

    @Override
    public String name() {
        return "image_search";
    }

    @Override
    public String displayName() {
        return "Image search";
    }

    @Override
    public String description() {
        return "Find images for a query and return thumbnail plus full-size URLs.";
    }

    @Override
    public ToolCategory category() {
        return ToolCategory.MEDIA;
    }

    @Override
    protected SearchVertical vertical() {
        return SearchVertical.IMAGES;
    }

    @Override
    protected int defaultResultCount() {
        return 8;
    }

    @Override
    protected String queryDescription() {
        return "What the images should show.";
    }
}
