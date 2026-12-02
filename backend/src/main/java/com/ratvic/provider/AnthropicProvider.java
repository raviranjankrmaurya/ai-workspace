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

/** Adapter for the Anthropic Messages API (streaming). */
public class AnthropicProvider implements AiProvider {

    private static final String ANTHROPIC_VERSION = "2023-06-01";

    private final ProviderSettings settings;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public AnthropicProvider(ProviderSettings settings, ObjectMapper objectMapper) {
        this.settings = settings;
        this.objectMapper = objectMapper;
        this.webClient = ProviderHttp.client(settings.baseUrl(), settings.timeoutOrDefault());
    }

    @Override
    public String key() {
        return "anthropic";
    }

    @Override
    public String displayName() {
        return "Anthropic";
    }

    @Override
    public boolean isConfigured() {
        return settings.configured();
    }

    @Override
    public Flux<ProviderChunk> stream(ChatCompletionRequest request) {
        if (!isConfigured()) {
            return Flux.error(new ProviderException("Anthropic is not configured."));
        }
        List<Map<String, String>> messages = new ArrayList<>();
        request.messages().forEach(message -> messages.add(
                Map.of("role", "assistant".equals(message.role()) ? "assistant" : "user",
                        "content", message.content())));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", request.model());
        body.put("max_tokens", request.maxTokens());
        body.put("stream", true);
        body.put("temperature", request.temperature());
        if (request.systemPrompt() != null && !request.systemPrompt().isBlank()) {
            body.put("system", request.systemPrompt());
        }
        body.put("messages", messages);

        return webClient.post()
                .uri("/v1/messages")
                .header("x-api-key", settings.apiKey())
                .header("anthropic-version", ANTHROPIC_VERSION)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .flatMap(errorBody -> Mono.error(new ProviderException(
                                "Anthropic returned HTTP " + response.statusCode().value() + ": "
                                        + ProviderHttp.truncate(errorBody, 300)))))
                .bodyToFlux(String.class)
                .filter(payload -> payload != null && !payload.isBlank())
                .mapNotNull(this::parse)
                .takeUntil(ProviderChunk::terminal);
    }

    private ProviderChunk parse(String payload) {
        try {
            JsonNode node = objectMapper.readTree(payload.trim());
            String type = node.path("type").asText("");
            switch (type) {
                case "content_block_delta" -> {
                    String text = node.path("delta").path("text").asText("");
                    return text.isEmpty() ? null : ProviderChunk.delta(text);
                }
                case "message_start" -> {
                    JsonNode usage = node.path("message").path("usage");
                    Integer inputTokens = usage.hasNonNull("input_tokens") ? usage.get("input_tokens").asInt() : null;
                    return inputTokens == null ? null
                            : new ProviderChunk("", inputTokens, null, null, false);
                }
                case "message_delta" -> {
                    Integer outputTokens = node.path("usage").hasNonNull("output_tokens")
                            ? node.path("usage").get("output_tokens").asInt() : null;
                    String stopReason = node.path("delta").path("stop_reason").asText("end_turn");
                    return ProviderChunk.end(stopReason, null, outputTokens);
                }
                case "message_stop" -> {
                    return null;
                }
                case "error" -> throw new ProviderException("Anthropic stream error: "
                        + node.path("error").path("message").asText("unknown error"));
                default -> {
                    return null;
                }
            }
        } catch (ProviderException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ProviderException("Could not parse Anthropic stream chunk.");
        }
    }
}
