package com.ratvic.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param apiKey  the provider key (never returned by the API)
 * @param baseUrl required only for custom providers, e.g. https://openrouter.ai/api/v1
 * @param model   required only for custom providers, e.g. meta-llama/llama-3.1-70b-instruct
 */
public record SaveUserKeyRequest(
        @NotBlank(message = "An API key is required")
        @Size(max = 400, message = "That key is too long")
        String apiKey,

        @Size(max = 400)
        String baseUrl,

        @Size(max = 200)
        String model) {
}
