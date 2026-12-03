package com.ratvic.conversation.dto;

import com.ratvic.conversation.Conversation;

import java.time.Instant;
import java.util.UUID;

public record ConversationSummary(
        UUID id,
        String type,
        String title,
        String modelKey,
        Instant createdAt,
        Instant updatedAt,
        boolean pinned,
        boolean archived) {

    public static ConversationSummary from(Conversation conversation) {
        return new ConversationSummary(
                conversation.getId(),
                conversation.getType().name(),
                conversation.getTitle(),
                conversation.getModelKey(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt(),
                conversation.isPinned(),
                conversation.isArchived());
    }
}
