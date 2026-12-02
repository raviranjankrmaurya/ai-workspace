package com.ratvic.search.provider;

import com.ratvic.common.exception.ProviderException;
import com.ratvic.config.ProviderSettings;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/** Brave Search API adapter (official API with subscription token) supporting web, images, videos and news. */
public class BraveSearchProvider implements SearchProvider {

    private final ProviderSettings settings;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public BraveSearchProvider(ProviderSettings settings, ObjectMapper objectMapper) {
        this.settings = settings;
        this.objectMapper = objectMapper;
        this.webClient = WebClient.builder()
                .baseUrl(settings.baseUrl() == null ? "https://api.search.brave.com" : settings.baseUrl())
                .build();
    }

    @Override
    public String key() {
        return "brave";
    }

    @Override
    public String displayName() {
        return "Brave Search";
    }

    @Override
    public boolean isConfigured() {
        return settings.configured();
    }

    private String path(SearchVertical vertical) {
        return switch (vertical) {
            case IMAGES -> "/res/v1/images/search";
            case VIDEOS -> "/res/v1/videos/search";
            case NEWS -> "/res/v1/news/search";
            case WEB -> "/res/v1/web/search";
        };
    }

    @Override
    public Mono<SearchProviderResult> search(SearchQuery query, SearchVertical vertical) {
        if (!isConfigured()) {
            return Mono.error(new ProviderException("Brave Search is not configured."));
        }
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(path(vertical))
                        .queryParam("q", query.text())
                        .queryParam("count", query.maxResults())
                        .queryParam("text_decorations", false)
                        .build())
                .header("X-Subscription-Token", settings.apiKey())
                .header("Accept", "application/json")
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .flatMap(errorBody -> Mono.error(new ProviderException(
                                "Brave Search returned HTTP " + response.statusCode().value() + "."))))
                .bodyToMono(String.class)
                .timeout(settings.timeoutOrDefault().plusSeconds(5))
                .map(payload -> parse(payload, vertical));
    }

    private SearchProviderResult parse(String payload, SearchVertical vertical) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            List<SearchResultItem> items = new ArrayList<>();
            JsonNode results = switch (vertical) {
                case IMAGES -> root.path("results");
                case VIDEOS -> root.path("results");
                case NEWS -> root.path("results");
                case WEB -> root.path("web").path("results");
            };
            for (JsonNode node : results) {
                String thumbnail = node.path("thumbnail").path("src").asText(null);
                String mediaUrl = switch (vertical) {
                    case IMAGES -> node.path("properties").path("url").asText(node.path("url").asText(""));
                    case VIDEOS -> node.path("properties").path("url").asText(node.path("url").asText(""));
                    default -> null;
                };
                items.add(new SearchResultItem(
                        node.path("title").asText(""),
                        node.path("url").asText(""),
                        node.path("description").asText(""),
                        node.path("age").asText(null),
                        null,
                        thumbnail,
                        mediaUrl));
            }
            List<String> related = new ArrayList<>();
            for (JsonNode node : root.path("query").path("altered")) {
                related.add(node.asText());
            }
            return new SearchProviderResult(items, related);
        } catch (Exception ex) {
            throw new ProviderException("Could not parse the Brave Search response.");
        }
    }
}
