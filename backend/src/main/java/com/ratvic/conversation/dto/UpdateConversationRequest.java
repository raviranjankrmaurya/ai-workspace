package com.ratvic.conversation.dto;

import jakarta.validation.constraints.Size;

/**
 * Partial update for a session: rename, pin or archive. Null fields are ignored.
 */
public record UpdateConversationRequest(
        @Size(max = 300, message = "Title must be at most 300 characters") String title,
        Boolean pinned,
        Boolean archived) {
}
