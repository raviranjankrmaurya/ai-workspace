package com.ratvic.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratvic.cache.CacheService;
import com.ratvic.config.CacheProperties;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.search.provider.SearchVertical;
import org.springframework.stereotype.Component;

/** Video search. Requires a provider with a video vertical (Brave or Serper). */
@Component
public class VideoSearchTool extends AbstractSearchTool {

    public VideoSearchTool(SearchProviderRegistry providerRegistry, CacheService cacheService,
                           CacheProperties cacheProperties, ObjectMapper objectMapper) {
        super(providerRegistry, cacheService, cacheProperties, objectMapper);
    }

    @Override
    public String name() {
        return "video_search";
    }

    @Override
    public String displayName() {
        return "Video search";
    }

    @Override
    public String description() {
        return "Find videos for a query and return thumbnails and playable page links.";
    }

    @Override
    public ToolCategory category() {
        return ToolCategory.MEDIA;
    }

    @Override
    protected SearchVertical vertical() {
        return SearchVertical.VIDEOS;
    }

    @Override
    protected int defaultResultCount() {
        return 6;
    }

    @Override
    protected String queryDescription() {
        return "What the videos should be about.";
    }
}
