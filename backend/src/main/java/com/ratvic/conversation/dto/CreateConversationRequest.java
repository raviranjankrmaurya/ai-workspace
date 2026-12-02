package com.ratvic.conversation.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateConversationRequest(
        @Size(max = 300, message = "Title must be at most 300 characters")
        String title,

        @Size(max = 120)
        String modelKey,

        @Pattern(regexp = "AI_CHAT|AI_SEARCH", message = "Type must be AI_CHAT or AI_SEARCH")
        String type) {
}
