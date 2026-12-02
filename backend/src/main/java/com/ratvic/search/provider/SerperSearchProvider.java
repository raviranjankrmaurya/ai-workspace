package com.ratvic.search.provider;

import com.ratvic.common.exception.ProviderException;
import com.ratvic.config.ProviderSettings;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Serper.dev adapter: a licensed Google SERP API with web, image, video and news verticals.
 * The HTML result page is never scraped.
 */
public class SerperSearchProvider implements SearchProvider {

    private final ProviderSettings settings;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public SerperSearchProvider(ProviderSettings settings, ObjectMapper objectMapper) {
        this.settings = settings;
        this.objectMapper = objectMapper;
        this.webClient = WebClient.builder()
                .baseUrl(settings.baseUrl() == null ? "https://google.serper.dev" : settings.baseUrl())
                .build();
    }

    @Override
    public String key() {
        return "serper";
    }

    @Override
    public String displayName() {
        return "Serper (Google SERP API)";
    }

    @Override
    public boolean isConfigured() {
        return settings.configured();
    }

    private String path(SearchVertical vertical) {
        return switch (vertical) {
            case IMAGES -> "/images";
            case VIDEOS -> "/videos";
            case NEWS -> "/news";
            case WEB -> "/search";
        };
    }

    @Override
    public Mono<SearchProviderResult> search(SearchQuery query, SearchVertical vertical) {
        if (!isConfigured()) {
            return Mono.error(new ProviderException("Serper is not configured."));
        }
        return webClient.post()
                .uri(path(vertical))
                .header("X-API-KEY", settings.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("q", query.text(), "num", query.maxResults()))
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .flatMap(errorBody -> Mono.error(new ProviderException(
                                "Serper returned HTTP " + response.statusCode().value() + "."))))
                .bodyToMono(String.class)
                .timeout(settings.timeoutOrDefault().plusSeconds(5))
                .map(payload -> parse(payload, vertical));
    }

    private SearchProviderResult parse(String payload, SearchVertical vertical) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            List<SearchResultItem> items = new ArrayList<>();
            switch (vertical) {
                case IMAGES -> {
                    for (JsonNode node : root.path("images")) {
                        items.add(new SearchResultItem(
                                node.path("title").asText(""),
                                node.path("link").asText(""),
                                "",
                                null,
                                null,
                                node.path("thumbnailUrl").asText(null),
                                node.path("imageUrl").asText(null)));
                    }
                }
                case VIDEOS -> {
                    for (JsonNode node : root.path("videos")) {
                        items.add(new SearchResultItem(
                                node.path("title").asText(""),
                                node.path("link").asText(""),
                                node.path("snippet").asText(""),
                                node.path("date").asText(null),
                                null,
                                node.path("thumbnailUrl").asText(node.path("imageUrl").asText(null)),
                                node.path("link").asText("")));
                    }
                }
                case NEWS -> {
                    for (JsonNode node : root.path("news")) {
                        String image = node.path("imageUrl").asText(null);
                        items.add(new SearchResultItem(
                                node.path("title").asText(""),
                                node.path("link").asText(""),
                                node.path("snippet").asText(""),
                                node.path("date").asText(null),
                                null,
                                image,
                                image));
                    }
                }
                default -> {
                    for (JsonNode node : root.path("organic")) {
                        items.add(new SearchResultItem(
                                node.path("title").asText(""),
                                node.path("link").asText(""),
                                node.path("snippet").asText(""),
                                node.path("date").asText(null),
                                null));
                    }
                }
            }
            List<String> related = new ArrayList<>();
            for (JsonNode node : root.path("relatedSearches")) {
                related.add(node.path("query").asText(""));
            }
            return new SearchProviderResult(items, related.stream().filter(s -> !s.isBlank()).toList());
        } catch (Exception ex) {
            throw new ProviderException("Could not parse the Serper response.");
        }
    }
}
