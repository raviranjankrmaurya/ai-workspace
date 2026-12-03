package com.ratvic.orchestration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * One request shape for the unified surface: search mode grounds the answer in live sources, chat mode
 * answers from the model alone, and incognito leaves no trace on the server.
 */
public record AskRequest(
        @NotBlank(message = "A question is required")
        @Size(max = 32000, message = "Message must be at most 32000 characters")
        String content,

        @Size(max = 120)
        String modelKey,

        @Pattern(regexp = "SEARCH|CHAT", message = "Mode must be SEARCH or CHAT")
        String mode,

        Boolean incognito,

        String conversationId,

        java.util.List<java.util.UUID> attachmentIds) {

    public boolean searchMode() {
        return mode == null || "SEARCH".equalsIgnoreCase(mode);
    }

    public boolean incognitoEnabled() {
        return Boolean.TRUE.equals(incognito);
    }
}
