package com.ratvic.orchestration;

import com.ratvic.provider.ChatCompletionRequest;
import com.ratvic.search.dto.SourceResponse;

import java.util.List;
import java.util.UUID;

/** Everything a streaming run needs, resolved inside a transaction. */
public record PreparedChat(
        UUID conversationId,
        UUID assistantMessageId,
        UUID userMessageId,
        UUID replacedMessageId,
        String modelKey,
        String providerKey,
        ChatCompletionRequest request,
        List<SourceResponse> sources,
        UUID searchSessionId,
        boolean ephemeral,
        UUID userId) {

    public boolean grounded() {
        return sources != null && !sources.isEmpty();
    }

    public PreparedChat withEphemeral(boolean value) {
        return new PreparedChat(conversationId, assistantMessageId, userMessageId, replacedMessageId, modelKey,
                providerKey, request, sources, searchSessionId, value, userId);
    }
}
