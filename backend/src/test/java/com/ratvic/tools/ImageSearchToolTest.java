package com.ratvic.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratvic.cache.CacheService;
import com.ratvic.cache.InMemoryCacheService;
import com.ratvic.config.CacheProperties;
import com.ratvic.config.ProviderSettings;
import com.ratvic.config.SearchProperties;
import com.ratvic.config.SearchProvidersProperties;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.support.FakeHttpServer;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ImageSearchToolTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final CacheService cache = new InMemoryCacheService(mapper);
    private final CacheProperties cacheProperties = new CacheProperties(false, 300, 600, 30);

    @Test
    void returnsThumbnailAndFullSizeUrls() throws Exception {
        String body = """
                {"images":[
                  {"title":"Rust logo","link":"https://rust-lang.org","thumbnailUrl":"https://img.example.com/t1.jpg",
                   "imageUrl":"https://img.example.com/full1.jpg"},
                  {"title":"Crab","link":"https://example.com/crab","thumbnailUrl":"https://img.example.com/t2.jpg",
                   "imageUrl":"https://img.example.com/full2.jpg"}
                ]}
                """;
        try (FakeHttpServer server = FakeHttpServer.json(200, body)) {
            SearchProviderRegistry registry = new SearchProviderRegistry(
                    new SearchProvidersProperties(null,
                            new ProviderSettings("", "http://localhost", Duration.ofSeconds(5)),
                            new ProviderSettings("serper-key", server.baseUrl(), Duration.ofSeconds(5))),
                    new SearchProperties("serper", 8, 600, 1200), mapper);
            ImageSearchTool tool = new ImageSearchTool(registry, cache, cacheProperties, mapper);

            ToolResult result = tool.execute(ToolContext.of(UUID.randomUUID()),
                    mapper.valueToTree(Map.of("query", "rust logo", "maxResults", 2)));

            assertThat(result.success()).isTrue();
            var hits = mapper.convertValue(result.data(), java.util.List.class);
            assertThat(hits).hasSize(2);
            var first = (Map<?, ?>) hits.get(0);
            assertThat(first.get("thumbnailUrl")).isEqualTo("https://img.example.com/t1.jpg");
            assertThat(first.get("mediaUrl")).isEqualTo("https://img.example.com/full1.jpg");
        }
    }

    @Test
    void servesRepeatedQueriesFromCache() throws Exception {
        String body = "{\"images\":[{\"title\":\"One\",\"link\":\"https://e.com\","
                + "\"thumbnailUrl\":\"https://img.example.com/t.jpg\",\"imageUrl\":\"https://img.example.com/f.jpg\"}]}";
        try (FakeHttpServer server = FakeHttpServer.json(200, body)) {
            SearchProviderRegistry registry = new SearchProviderRegistry(
                    new SearchProvidersProperties(null,
                            new ProviderSettings("", "http://localhost", Duration.ofSeconds(5)),
                            new ProviderSettings("serper-key", server.baseUrl(), Duration.ofSeconds(5))),
                    new SearchProperties("serper", 8, 600, 1200), mapper);
            ImageSearchTool tool = new ImageSearchTool(registry, cache, cacheProperties, mapper);

            tool.execute(ToolContext.of(UUID.randomUUID()), mapper.valueToTree(Map.of("query", "same query")));
            ToolResult second = tool.execute(ToolContext.of(UUID.randomUUID()),
                    mapper.valueToTree(Map.of("query", "same query")));

            assertThat(second.summary()).contains("cached");
            assertThat(server.requestBodies()).hasSize(1);
        }
    }
}
