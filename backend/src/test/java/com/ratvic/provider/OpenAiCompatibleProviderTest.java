package com.ratvic.provider;

import com.ratvic.common.exception.ProviderException;
import com.ratvic.config.ProviderSettings;
import com.ratvic.support.FakeHttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiCompatibleProviderTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private ChatCompletionRequest request() {
        return new ChatCompletionRequest("gpt-4o-mini", "be brief",
                List.of(ChatMessage.user("hi")), 0.2, 128);
    }

    @Test
    void streamsDeltasAndReportsUsage() throws Exception {
        String body = """
                data: {"choices":[{"delta":{"content":"Hello"},"finish_reason":null}]}

                data: {"choices":[{"delta":{"content":", world"},"finish_reason":null}]}

                data: {"choices":[{"delta":{},"finish_reason":"stop"}],"usage":{"prompt_tokens":11,"completion_tokens":3}}

                data: [DONE]

                """;
        try (FakeHttpServer server = FakeHttpServer.sse(body)) {
            OpenAiCompatibleProvider provider = new OpenAiCompatibleProvider("openai", "OpenAI",
                    new ProviderSettings("test-key", server.baseUrl(), Duration.ofSeconds(5)), mapper);

            List<ProviderChunk> chunks = provider.stream(request()).collectList().block(Duration.ofSeconds(10));

            assertThat(chunks).isNotNull();
            StringBuilder text = new StringBuilder();
            chunks.forEach(chunk -> text.append(chunk.text()));
            assertThat(text.toString()).isEqualTo("Hello, world");
            ProviderChunk terminal = chunks.get(chunks.size() - 1);
            assertThat(terminal.terminal()).isTrue();
            assertThat(terminal.finishReason()).isEqualTo("stop");
            assertThat(terminal.inputTokens()).isEqualTo(11);
            assertThat(terminal.outputTokens()).isEqualTo(3);
            assertThat(server.requestBodies().get(0)).contains("\"model\":\"gpt-4o-mini\"")
                    .contains("\"stream\":true");
        }
    }

    @Test
    void surfacesProviderHttpErrors() throws Exception {
        try (FakeHttpServer server = FakeHttpServer.json(401, "{\"error\":\"invalid api key\"}")) {
            OpenAiCompatibleProvider provider = new OpenAiCompatibleProvider("openai", "OpenAI",
                    new ProviderSettings("bad-key", server.baseUrl(), Duration.ofSeconds(5)), mapper);

            List<ProviderChunk> chunks = new ArrayList<>();
            assertThatThrownBy(() -> provider.stream(request())
                    .doOnNext(chunks::add)
                    .collectList()
                    .block(Duration.ofSeconds(10)))
                    .isInstanceOf(ProviderException.class)
                    .hasMessageContaining("401");
        }
    }

    @Test
    void reportsUnconfiguredProvider() {
        OpenAiCompatibleProvider provider = new OpenAiCompatibleProvider("openai", "OpenAI",
                new ProviderSettings("", "http://localhost", Duration.ofSeconds(1)), mapper);
        assertThat(provider.isConfigured()).isFalse();
        assertThatThrownBy(() -> provider.stream(request()).collectList().block(Duration.ofSeconds(5)))
                .isInstanceOf(ProviderException.class);
    }
}
