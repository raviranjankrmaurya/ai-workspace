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

/**
 * Adapter for providers exposing the OpenAI chat-completions wire format
 * (OpenAI, DeepSeek, xAI, Mistral, Groq).
 */
public class OpenAiCompatibleProvider implements AiProvider {

    private final String key;
    private final String displayName;
    private final ProviderSettings settings;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public OpenAiCompatibleProvider(String key, String displayName, ProviderSettings settings,
                                    ObjectMapper objectMapper) {
        this.key = key;
        this.displayName = displayName;
        this.settings = settings;
        this.objectMapper = objectMapper;
        this.webClient = ProviderHttp.client(settings.baseUrl(), settings.timeoutOrDefault());
    }

    @Override
    public String key() {
        return key;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    @Override
    public boolean isConfigured() {
        return settings.configured();
    }

    @Override
    public Flux<ProviderChunk> stream(ChatCompletionRequest request) {
        if (!isConfigured()) {
            return Flux.error(new ProviderException(displayName + " is not configured."));
        }
        List<Map<String, String>> messages = new ArrayList<>();
        if (request.systemPrompt() != null && !request.systemPrompt().isBlank()) {
            messages.add(Map.of("role", "system", "content", request.systemPrompt()));
        }
        request.messages().forEach(message -> messages.add(Map.of("role", message.role(), "content", message.content())));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", request.model());
        body.put("messages", messages);
        body.put("stream", true);
        body.put("stream_options", Map.of("include_usage", true));
        body.put("temperature", request.temperature());
        body.put("max_tokens", request.maxTokens());

        return webClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + settings.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .flatMap(errorBody -> Mono.error(new ProviderException(
                                displayName + " returned HTTP " + response.statusCode().value() + ": "
                                        + ProviderHttp.truncate(errorBody, 300)))))
                .bodyToFlux(String.class)
                .filter(payload -> payload != null && !payload.isBlank())
                .map(this::parse)
                .filter(chunk -> chunk != null)
                .takeUntil(ProviderChunk::terminal);
    }

    private ProviderChunk parse(String payload) {
        String trimmed = payload.trim();
        if ("[DONE]".equals(trimmed)) {
            return ProviderChunk.end("stop", null, null);
        }
        try {
            JsonNode node = objectMapper.readTree(trimmed);
            JsonNode usage = node.path("usage");
            Integer inputTokens = usage.hasNonNull("prompt_tokens") ? usage.get("prompt_tokens").asInt() : null;
            Integer outputTokens = usage.hasNonNull("completion_tokens") ? usage.get("completion_tokens").asInt() : null;
            JsonNode choices = node.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                return inputTokens == null ? null : ProviderChunk.end(null, inputTokens, outputTokens);
            }
            JsonNode choice = choices.get(0);
            String finishReason = choice.path("finish_reason").isNull() ? null : choice.path("finish_reason").asText(null);
            String text = choice.path("delta").path("content").asText("");
            if (finishReason != null) {
                return new ProviderChunk(text, inputTokens, outputTokens, finishReason, true);
            }
            return new ProviderChunk(text, inputTokens, outputTokens, null, false);
        } catch (Exception ex) {
            throw new ProviderException("Could not parse " + displayName + " stream chunk.");
        }
    }
}
