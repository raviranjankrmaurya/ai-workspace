package com.ratvic.user.dto;

import com.ratvic.user.AppUser;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String displayName,
        String role,
        String defaultModelKey,
        String theme,
        boolean emailVerified,
        Instant createdAt) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole().name(),
                user.getDefaultModelKey(),
                user.getTheme(),
                user.isEmailVerified(),
                user.getCreatedAt());
    }
}
