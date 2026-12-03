package com.ratvic.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @jakarta.validation.constraints.Size(max = 32) String username,
        @jakarta.validation.constraints.Size(max = 120) String profession,
        @jakarta.validation.constraints.Size(max = 2000) String about,
        @jakarta.validation.constraints.Size(max = 4000) String instructions,
        @Size(min = 2, max = 120, message = "Display name must be between 2 and 120 characters")
        String displayName,

        @Size(max = 120)
        String defaultModelKey,

        @Pattern(regexp = "light|dark|system", message = "Theme must be light, dark or system")
        String theme) {
}
