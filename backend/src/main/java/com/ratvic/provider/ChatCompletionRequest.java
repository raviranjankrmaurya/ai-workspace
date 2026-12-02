package com.ratvic.provider;

import java.util.List;

public record ChatCompletionRequest(
        String model,
        String systemPrompt,
        List<ChatMessage> messages,
        double temperature,
        int maxTokens) {
}
