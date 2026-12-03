package com.ratvic.user.dto;

import com.ratvic.user.AppUser;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String username,
        String displayName,
        String role,
        String defaultModelKey,
        String theme,
        boolean emailVerified,
        String profession,
        String about,
        String instructions,
        Instant createdAt) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole().name(),
                user.getDefaultModelKey(),
                user.getTheme(),
                user.isEmailVerified(),
                user.getProfession(),
                user.getAbout(),
                user.getInstructions(),
                user.getCreatedAt());
    }
}
