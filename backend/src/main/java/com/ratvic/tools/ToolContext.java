package com.ratvic.tools;

import java.util.UUID;

/** Who is calling a tool, and from where (all fields after userId are optional). */
public record ToolContext(UUID userId, UUID conversationId, UUID messageId) {

    public static ToolContext of(UUID userId) {
        return new ToolContext(userId, null, null);
    }
}
