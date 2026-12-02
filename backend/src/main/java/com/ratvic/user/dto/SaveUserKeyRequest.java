package com.ratvic.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveUserKeyRequest(
        @NotBlank(message = "An API key is required")
        @Size(max = 400, message = "That key is too long")
        String apiKey) {
}
