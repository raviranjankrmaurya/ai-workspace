package com.ratvic.provider;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Common contract every AI provider adapter implements. */
public interface AiProvider {

    /** Stable key that matches {@code model_providers.provider_key} and the configuration block. */
    String key();

    String displayName();

    /** True when credentials for this provider are present in configuration. */
    boolean isConfigured();

    /** Streams a completion. Errors must be raised as {@code ProviderException}. */
    Flux<ProviderChunk> stream(ChatCompletionRequest request);

    /** Convenience wrapper that collects the streamed response. */
    default Mono<ProviderResult> complete(ChatCompletionRequest request) {
        StringBuilder text = new StringBuilder();
        int[] tokens = new int[2];
        String[] finish = new String[1];
        return stream(request)
                .doOnNext(chunk -> {
                    if (chunk.text() != null) {
                        text.append(chunk.text());
                    }
                    if (chunk.inputTokens() != null) {
                        tokens[0] = chunk.inputTokens();
                    }
                    if (chunk.outputTokens() != null) {
                        tokens[1] = chunk.outputTokens();
                    }
                    if (chunk.finishReason() != null) {
                        finish[0] = chunk.finishReason();
                    }
                })
                .then(Mono.fromSupplier(() -> new ProviderResult(
                        text.toString(),
                        tokens[0] == 0 ? null : tokens[0],
                        tokens[1] == 0 ? null : tokens[1],
                        finish[0])));
    }
}
