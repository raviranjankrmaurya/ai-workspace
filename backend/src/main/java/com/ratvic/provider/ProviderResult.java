package com.ratvic.provider;

public record ProviderResult(String text, Integer inputTokens, Integer outputTokens, String finishReason) {
}
