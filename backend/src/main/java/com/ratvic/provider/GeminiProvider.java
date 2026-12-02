package com.ratvic.provider;

import com.ratvic.common.exception.ProviderException;
import com.ratvic.config.ProviderSettings;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Adapter for the Google Gemini generateContent streaming API. */
public class GeminiProvider implements AiProvider {

    private final ProviderSettings settings;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public GeminiProvider(ProviderSettings settings, ObjectMapper objectMapper) {
        this.settings = settings;
        this.objectMapper = objectMapper;
        this.webClient = ProviderHttp.client(settings.baseUrl(), settings.timeoutOrDefault());
    }

    @Override
    public String key() {
        return "google";
    }

    @Override
    public String displayName() {
        return "Google Gemini";
    }

    @Override
    public boolean isConfigured() {
        return settings.configured();
    }

    @Override
    public Flux<ProviderChunk> stream(ChatCompletionRequest request) {
        if (!isConfigured()) {
            return Flux.error(new ProviderException("Google Gemini is not configured."));
        }
        List<Map<String, Object>> contents = new ArrayList<>();
        request.messages().forEach(message -> contents.add(Map.of(
                "role", "assistant".equals(message.role()) ? "model" : "user",
                "parts", List.of(Map.of("text", message.content())))));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contents", contents);
        body.put("generationConfig", Map.of(
                "temperature", request.temperature(),
                "maxOutputTokens", request.maxTokens()));
        if (request.systemPrompt() != null && !request.systemPrompt().isBlank()) {
            body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", request.systemPrompt()))));
        }

        return webClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1beta/models/{model}:streamGenerateContent")
                        .queryParam("alt", "sse")
                        .queryParam("key", settings.apiKey())
                        .build(request.model()))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .flatMap(errorBody -> Mono.error(new ProviderException(
                                "Google Gemini returned HTTP " + response.statusCode().value() + ": "
                                        + ProviderHttp.truncate(errorBody, 300)))))
                .bodyToFlux(String.class)
                .filter(payload -> payload != null && !payload.isBlank())
                .mapNotNull(this::parse)
                .takeUntil(ProviderChunk::terminal);
    }

    private ProviderChunk parse(String payload) {
        try {
            JsonNode node = objectMapper.readTree(payload.trim());
            JsonNode candidates = node.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                return null;
            }
            JsonNode candidate = candidates.get(0);
            StringBuilder text = new StringBuilder();
            candidate.path("content").path("parts").forEach(part -> text.append(part.path("text").asText("")));
            JsonNode usage = node.path("usageMetadata");
            Integer inputTokens = usage.hasNonNull("promptTokenCount") ? usage.get("promptTokenCount").asInt() : null;
            Integer outputTokens = usage.hasNonNull("candidatesTokenCount")
                    ? usage.get("candidatesTokenCount").asInt() : null;
            String finishReason = candidate.path("finishReason").isNull()
                    ? null : candidate.path("finishReason").asText(null);
            if (finishReason != null) {
                return new ProviderChunk(text.toString(), inputTokens, outputTokens, finishReason, true);
            }
            return text.isEmpty() ? null : new ProviderChunk(text.toString(), inputTokens, outputTokens, null, false);
        } catch (Exception ex) {
            throw new ProviderException("Could not parse Google Gemini stream chunk.");
        }
    }
}
