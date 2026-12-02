package com.ratvic.search;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratvic.cache.CacheService;
import com.ratvic.common.exception.ProviderNotConfiguredException;
import com.ratvic.config.SearchProperties;
import com.ratvic.search.provider.SearchProvider;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.tools.ToolContext;
import com.ratvic.tools.ToolRunner;
import com.ratvic.tools.dto.SearchHit;
import com.ratvic.tools.dto.ToolResultDto;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Discover feed: live headlines for a topic, retrieved through the configured search provider and
 * cached so the page costs one provider call per topic per TTL.
 */
@Service
public class DiscoverService {

    public record DiscoverItem(String title, String url, String domain, String snippet, String publishedAt,
                               String thumbnailUrl, String mediaUrl) {
    }

    public record DiscoverFeed(String topic, String provider, List<DiscoverItem> items, Instant generatedAt,
                               boolean cached) {
    }

    private static final Duration TTL = Duration.ofMinutes(10);

    private final ToolRunner toolRunner;
    private final SearchProviderRegistry searchProviderRegistry;
    private final SearchProperties searchProperties;
    private final CacheService cacheService;
    private final ObjectMapper objectMapper;

    public DiscoverService(ToolRunner toolRunner,
                           SearchProviderRegistry searchProviderRegistry,
                           SearchProperties searchProperties,
                           CacheService cacheService,
                           ObjectMapper objectMapper) {
        this.toolRunner = toolRunner;
        this.searchProviderRegistry = searchProviderRegistry;
        this.searchProperties = searchProperties;
        this.cacheService = cacheService;
        this.objectMapper = objectMapper;
    }

    private record CachedFeed(List<DiscoverItem> items, String generatedAt, String provider) {
    }

    public DiscoverFeed feed(UUID userId, String topic, int limit) {
        SearchProvider provider = searchProviderRegistry.requireProvider();
        String normalisedTopic = normalise(topic);
        int capped = Math.max(3, Math.min(limit, 24));
        String cacheKey = "discover:" + normalisedTopic + ":" + capped + ":" + provider.key();

        CachedFeed cached = cacheService.get(cacheKey, CachedFeed.class).orElse(null);
        if (cached != null) {
            return new DiscoverFeed(normalisedTopic, cached.provider(), cached.items(),
                    Instant.parse(cached.generatedAt()), true);
        }

        ToolResultDto result = toolRunner.execute("news_search", ToolContext.of(userId),
                objectMapper.valueToTree(Map.of("query", queryFor(normalisedTopic), "maxResults", capped)));
        if (!result.success()) {
            throw new ProviderNotConfiguredException(
                    result.error() == null ? "The news provider is not available." : result.error());
        }
        List<SearchHit> hits = result.data() == null ? List.of()
                : objectMapper.convertValue(result.data(), new TypeReference<List<SearchHit>>() {
                });
        List<DiscoverItem> items = hits.stream()
                .map(hit -> new DiscoverItem(hit.title(), hit.url(), hit.domain(), hit.snippet(),
                        hit.publishedAt(), hit.thumbnailUrl(), hit.mediaUrl()))
                .toList();

        Instant generatedAt = Instant.now();
        cacheService.put(cacheKey, new CachedFeed(items, generatedAt.toString(), provider.key()), TTL);
        return new DiscoverFeed(normalisedTopic, provider.key(), items, generatedAt, false);
    }

    private String normalise(String topic) {
        if (topic == null || topic.isBlank()) {
            return "top";
        }
        String value = topic.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "");
        return value.isBlank() ? "top" : value;
    }

    private String queryFor(String topic) {
        return switch (topic) {
            case "technology" -> "latest technology news today";
            case "ai" -> "artificial intelligence news today";
            case "business" -> "business and markets news today";
            case "science" -> "science discovery news today";
            case "sports" -> "sports news today";
            case "india" -> "India news today";
            case "world" -> "world news today";
            default -> "top news today";
        };
    }

    public List<String> topics() {
        return List.of("top", "technology", "ai", "business", "science", "sports", "india", "world");
    }
}
