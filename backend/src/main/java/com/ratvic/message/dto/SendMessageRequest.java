package com.ratvic.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @NotBlank(message = "Message content is required")
        @Size(max = 32000, message = "Message must be at most 32000 characters")
        String content,

        @Size(max = 120)
        String modelKey,

        /** When true the turn is grounded in fresh web results, Perplexity style. */
        Boolean webSearch) {

    public boolean webSearchEnabled() {
        return Boolean.TRUE.equals(webSearch);
    }
}
