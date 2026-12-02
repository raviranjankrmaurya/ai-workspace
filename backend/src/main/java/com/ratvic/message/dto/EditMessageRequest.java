package com.ratvic.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EditMessageRequest(
        @NotBlank(message = "Message content is required")
        @Size(max = 32000, message = "Message must be at most 32000 characters")
        String content) {
}
