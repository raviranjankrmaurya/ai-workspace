package com.ratvic.search;

import com.ratvic.provider.ChatCompletionRequest;
import com.ratvic.search.dto.SourceResponse;

import java.util.List;
import java.util.UUID;

public record SearchPrepared(
        UUID conversationId,
        UUID sessionId,
        UUID assistantMessageId,
        String query,
        String modelKey,
        String providerKey,
        String searchProviderKey,
        ChatCompletionRequest request,
        List<SourceResponse> sources,
        List<String> relatedQuestions,
        UUID userId) {
}
