package com.ratvic.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ratvic.cache.CacheService;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.config.CacheProperties;
import com.ratvic.search.provider.SearchProvider;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.search.provider.SearchProviderResult;
import com.ratvic.search.provider.SearchQuery;
import com.ratvic.search.provider.SearchVertical;
import com.ratvic.tools.dto.SearchHit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Shared execution for the search-backed tools. Results are cached per provider, vertical and
 * query so repeated questions cost one provider call, not one per user turn.
 */
public abstract class AbstractSearchTool implements Tool {

    protected final SearchProviderRegistry providerRegistry;
    protected final CacheService cacheService;
    protected final CacheProperties cacheProperties;
    protected final ObjectMapper objectMapper;

    protected AbstractSearchTool(SearchProviderRegistry providerRegistry, CacheService cacheService,
                                 CacheProperties cacheProperties, ObjectMapper objectMapper) {
        this.providerRegistry = providerRegistry;
        this.cacheService = cacheService;
        this.cacheProperties = cacheProperties;
        this.objectMapper = objectMapper;
    }

    protected abstract SearchVertical vertical();

    protected abstract int defaultResultCount();

    protected abstract String queryDescription();

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        ObjectNode query = properties.putObject("query");
        query.put("type", "string");
        query.put("description", queryDescription());
        ObjectNode maxResults = properties.putObject("maxResults");
        maxResults.put("type", "integer");
        maxResults.put("minimum", 1);
        maxResults.put("maximum", 10);
        maxResults.put("default", defaultResultCount());
        schema.putArray("required").add("query");
        return schema;
    }

    @Override
    public ToolResult execute(ToolContext context, JsonNode input) {
        long startedAt = System.currentTimeMillis();
        String query = text(input, "query");
        if (query == null || query.isBlank()) {
            throw new BadRequestException("A query is required.");
        }
        int maxResults = intValue(input, "maxResults", defaultResultCount());
        maxResults = Math.max(1, Math.min(maxResults, 10));

        SearchProvider provider = providerRegistry.requireProvider();
        String cacheKey = "tool:" + name() + ":" + provider.key() + ":" + digest(query + "|" + maxResults);
        List<SearchHit> cached = cacheService.get(cacheKey, HitList.class).map(HitList::hits).orElse(null);
        if (cached != null) {
            return ToolResult.ok(cached, cached.size() + " " + vertical().name().toLowerCase()
                    + " results (cached)", System.currentTimeMillis() - startedAt);
        }

        SearchProviderResult result = provider.search(new SearchQuery(query, maxResults), vertical())
                .block(Duration.ofSeconds(30));
        List<SearchHit> hits = new ArrayList<>();
        if (result != null && result.items() != null) {
            int index = 1;
            for (var item : result.items()) {
                hits.add(SearchHit.from(index++, item));
            }
        }
        cacheService.put(cacheKey, new HitList(hits), cacheProperties.searchResultsTtl());
        return ToolResult.ok(hits, hits.size() + " " + vertical().name().toLowerCase() + " results from "
                + provider.displayName(), System.currentTimeMillis() - startedAt);
    }

    /** Wrapper so the cache can round-trip a typed list through JSON. */
    public record HitList(List<SearchHit> hits) {
    }

    protected String text(JsonNode input, String field) {
        return input.hasNonNull(field) ? input.get(field).asText() : null;
    }

    protected int intValue(JsonNode input, String field, int fallback) {
        return input.hasNonNull(field) ? input.get(field).asInt(fallback) : fallback;
    }

    private String digest(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8))).substring(0, 32);
        } catch (Exception ex) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
