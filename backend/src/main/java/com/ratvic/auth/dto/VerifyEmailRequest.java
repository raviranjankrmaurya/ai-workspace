package com.ratvic.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyEmailRequest(@NotBlank(message = "A verification token is required") String token) {
}
