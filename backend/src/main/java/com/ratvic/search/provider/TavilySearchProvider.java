package com.ratvic.search.provider;

import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.ProviderException;
import com.ratvic.config.ProviderSettings;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tavily search API adapter (official, paid API; terms permit programmatic use). */
public class TavilySearchProvider implements SearchProvider {

    private final ProviderSettings settings;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public TavilySearchProvider(ProviderSettings settings, ObjectMapper objectMapper) {
        this.settings = settings;
        this.objectMapper = objectMapper;
        this.webClient = WebClient.builder()
                .baseUrl(settings.baseUrl() == null ? "https://api.tavily.com" : settings.baseUrl())
                .build();
    }

    @Override
    public String key() {
        return "tavily";
    }

    @Override
    public String displayName() {
        return "Tavily";
    }

    @Override
    public boolean isConfigured() {
        return settings.configured();
    }

    @Override
    public Mono<SearchProviderResult> search(SearchQuery query, SearchVertical vertical) {
        if (!isConfigured()) {
            return Mono.error(new ProviderException("Tavily is not configured."));
        }
        if (vertical == SearchVertical.VIDEOS) {
            return Mono.error(new BadRequestException(
                    "Tavily does not return video results. Use a Brave or Serper key for video search."));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("api_key", settings.apiKey());
        body.put("query", query.text());
        body.put("max_results", query.maxResults());
        body.put("search_depth", "basic");
        body.put("include_answer", false);
        body.put("include_raw_content", false);
        if (vertical == SearchVertical.NEWS) {
            body.put("topic", "news");
        }
        if (vertical == SearchVertical.IMAGES) {
            body.put("include_images", true);
        }

        return webClient.post()
                .uri("/search")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .flatMap(errorBody -> Mono.error(new ProviderException(
                                "Tavily returned HTTP " + response.statusCode().value() + "."))))
                .bodyToMono(String.class)
                .timeout(settings.timeoutOrDefault().plusSeconds(5))
                .map(payload -> parse(payload, vertical));
    }

    private SearchProviderResult parse(String payload, SearchVertical vertical) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            List<SearchResultItem> items = new ArrayList<>();
            if (vertical == SearchVertical.IMAGES) {
                int index = 0;
                for (JsonNode image : root.path("images")) {
                    String url = image.isTextual() ? image.asText() : image.path("url").asText("");
                    if (url.isBlank()) {
                        continue;
                    }
                    items.add(new SearchResultItem("Image " + (++index), url, "", null, null, url, url));
                }
                return new SearchProviderResult(items, List.of());
            }
            for (JsonNode node : root.path("results")) {
                items.add(new SearchResultItem(
                        node.path("title").asText(""),
                        node.path("url").asText(""),
                        node.path("content").asText(""),
                        node.path("published_date").asText(null),
                        node.path("score").isNumber() ? node.path("score").asDouble() : null));
            }
            return new SearchProviderResult(items, List.of());
        } catch (Exception ex) {
            throw new ProviderException("Could not parse the Tavily response.");
        }
    }
}
