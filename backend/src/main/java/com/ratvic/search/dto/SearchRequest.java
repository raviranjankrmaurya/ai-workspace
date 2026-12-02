package com.ratvic.search.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SearchRequest(
        @NotBlank(message = "A search query is required")
        @Size(max = 2000, message = "Query must be at most 2000 characters")
        String query,

        @Size(max = 120)
        String modelKey,

        @Min(value = 1, message = "maxResults must be at least 1")
        @Max(value = 10, message = "maxResults must be at most 10")
        Integer maxResults) {
}
