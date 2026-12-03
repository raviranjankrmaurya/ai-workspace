package com.ratvic.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record GoogleLoginRequest(@NotBlank(message = "A Google credential is required") String idToken) {
}
