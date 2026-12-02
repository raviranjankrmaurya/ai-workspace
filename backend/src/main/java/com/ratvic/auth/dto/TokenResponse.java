package com.ratvic.auth.dto;

import com.ratvic.user.dto.UserResponse;

/**
 * @param verification present only on register/resend, so the UI can say whether the mail really left
 */
public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user,
                            VerificationStatusResponse verification) {

    public TokenResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
        this(accessToken, tokenType, expiresInSeconds, user, null);
    }
}
