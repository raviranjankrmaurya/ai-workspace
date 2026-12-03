package com.ratvic.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @jakarta.validation.constraints.Size(max = 32) String username,
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 320)
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 10, max = 200, message = "Password must be at least 10 characters")
        @Pattern(regexp = ".*[A-Za-z].*", message = "Password must contain a letter")
        @Pattern(regexp = ".*\\d.*", message = "Password must contain a digit")
        String password,

        @Size(min = 2, max = 120, message = "Display name must be between 2 and 120 characters")
        String displayName) {
}
