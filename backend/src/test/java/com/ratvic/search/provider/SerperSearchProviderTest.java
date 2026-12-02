package com.ratvic.search.provider;

import com.ratvic.config.ProviderSettings;
import com.ratvic.support.FakeHttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class SerperSearchProviderTest {

    @Test
    void normalizesOrganicResultsAndRelatedSearches() throws Exception {
        String body = """
                {
                  "organic": [
                    {"title": "Spring Boot 3.4 released", "link": "https://spring.io/blog/3-4",
                     "snippet": "Spring Boot 3.4 is now generally available."},
                    {"title": "Spring Boot docs", "link": "https://docs.spring.io/spring-boot",
                     "snippet": "Reference documentation."}
                  ],
                  "relatedSearches": [{"query": "spring boot 3.4 migration guide"}]
                }
                """;
        try (FakeHttpServer server = FakeHttpServer.json(200, body)) {
            SerperSearchProvider provider = new SerperSearchProvider(
                    new ProviderSettings("serper-key", server.baseUrl(), Duration.ofSeconds(5)),
                    new ObjectMapper());

            SearchProviderResult result = provider.search(new SearchQuery("spring boot 3.4", 5))
                    .block(Duration.ofSeconds(10));

            assertThat(result).isNotNull();
            assertThat(result.items()).hasSize(2);
            assertThat(result.items().get(0).title()).isEqualTo("Spring Boot 3.4 released");
            assertThat(result.items().get(0).url()).isEqualTo("https://spring.io/blog/3-4");
            assertThat(result.relatedQuestions()).containsExactly("spring boot 3.4 migration guide");
            assertThat(server.requestHeaders().get(0)).containsIgnoringCase("x-api-key");
        }
    }
}
