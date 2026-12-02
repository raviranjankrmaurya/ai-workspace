package com.ratvic.provider;

import com.ratvic.config.ProviderSettings;
import com.ratvic.support.FakeHttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnthropicProviderTest {

    @Test
    void streamsAnthropicEvents() throws Exception {
        String body = """
                event: message_start
                data: {"type":"message_start","message":{"usage":{"input_tokens":25}}}

                event: content_block_delta
                data: {"type":"content_block_delta","delta":{"type":"text_delta","text":"Bonjour"}}

                event: content_block_delta
                data: {"type":"content_block_delta","delta":{"type":"text_delta","text":"!"}}

                event: message_delta
                data: {"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":2}}

                event: message_stop
                data: {"type":"message_stop"}

                """;
        try (FakeHttpServer server = FakeHttpServer.sse(body)) {
            AnthropicProvider provider = new AnthropicProvider(
                    new ProviderSettings("test-key", server.baseUrl(), Duration.ofSeconds(5)),
                    new ObjectMapper());

            List<ProviderChunk> chunks = provider.stream(new ChatCompletionRequest(
                            "claude-sonnet-4-20250514", null, List.of(ChatMessage.user("salut")), 0.4, 256))
                    .collectList().block(Duration.ofSeconds(10));

            assertThat(chunks).isNotNull();
            String text = chunks.stream().map(ProviderChunk::text).reduce("", String::concat);
            assertThat(text).isEqualTo("Bonjour!");
            ProviderChunk terminal = chunks.get(chunks.size() - 1);
            assertThat(terminal.terminal()).isTrue();
            assertThat(terminal.outputTokens()).isEqualTo(2);
            assertThat(server.requestHeaders().get(0)).containsIgnoringCase("x-api-key");
        }
    }
}
