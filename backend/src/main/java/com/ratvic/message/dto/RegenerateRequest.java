package com.ratvic.message.dto;

import jakarta.validation.constraints.Size;

public record RegenerateRequest(@Size(max = 120) String modelKey) {
}
