package com.ratvic.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        String email,

        @NotBlank(message = "The code is required")
        @Pattern(regexp = "\\s*\\d{6}\\s*", message = "The code is six digits")
        String otp) {
}
