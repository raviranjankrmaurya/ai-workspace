package com.ratvic.provider;

/**
 * One incremental unit of a provider response.
 *
 * @param text         delta text (may be empty)
 * @param inputTokens  prompt tokens, reported on the terminal chunk when the provider supplies them
 * @param outputTokens completion tokens, reported on the terminal chunk when the provider supplies them
 * @param finishReason provider stop reason, set on the terminal chunk
 * @param terminal     true when no further chunks follow
 */
public record ProviderChunk(String text, Integer inputTokens, Integer outputTokens, String finishReason,
                            boolean terminal) {

    public static ProviderChunk delta(String text) {
        return new ProviderChunk(text, null, null, null, false);
    }

    public static ProviderChunk end(String finishReason, Integer inputTokens, Integer outputTokens) {
        return new ProviderChunk("", inputTokens, outputTokens, finishReason, true);
    }
}
