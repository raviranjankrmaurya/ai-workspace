package com.ratvic.search.dto;

import com.ratvic.conversation.Conversation;
import com.ratvic.search.SearchSession;

import java.time.Instant;
import java.util.UUID;

public record SearchHistoryItem(
        UUID conversationId,
        String title,
        String query,
        String provider,
        String status,
        int resultCount,
        Instant createdAt,
        Instant updatedAt) {

    public static SearchHistoryItem from(Conversation conversation, SearchSession session) {
        return new SearchHistoryItem(
                conversation.getId(),
                conversation.getTitle(),
                session == null ? conversation.getTitle() : session.getQuery(),
                session == null ? null : session.getProvider(),
                session == null ? null : session.getStatus().name(),
                session == null ? 0 : session.getResultCount(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt());
    }
}
