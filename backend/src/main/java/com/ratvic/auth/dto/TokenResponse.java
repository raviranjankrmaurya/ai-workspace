package com.ratvic.auth.dto;

import com.ratvic.user.dto.UserResponse;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
}
