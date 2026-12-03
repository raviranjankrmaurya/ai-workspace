package com.ratvic.auth;

import com.ratvic.auth.dto.GoogleLoginRequest;
import com.ratvic.auth.dto.LoginRequest;
import com.ratvic.auth.dto.RegisterRequest;
import com.ratvic.auth.dto.VerificationStatusResponse;
import com.ratvic.auth.dto.VerifyEmailRequest;
import com.ratvic.auth.dto.VerifyOtpRequest;
import com.ratvic.auth.dto.TokenResponse;
import com.ratvic.common.api.ApiResponse;
import com.ratvic.config.SecurityProperties;
import com.ratvic.security.UserPrincipal;
import com.ratvic.user.AppUser;
import com.ratvic.user.UserService;
import com.ratvic.user.dto.UserResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final SecurityProperties securityProperties;
    private final EmailVerificationService emailVerificationService;
    private final GoogleAuthService googleAuthService;

    public AuthController(AuthService authService,
                          UserService userService,
                          SecurityProperties securityProperties,
                          EmailVerificationService emailVerificationService,
                          GoogleAuthService googleAuthService) {
        this.authService = authService;
        this.userService = userService;
        this.securityProperties = securityProperties;
        this.emailVerificationService = emailVerificationService;
        this.googleAuthService = googleAuthService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<TokenResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthService.Session session = authService.register(request);
        // Sent after the account exists; a delivery failure never blocks sign-up.
        EmailVerificationService.SendResult sent = emailVerificationService.send(session.user());
        VerificationStatusResponse verification = new VerificationStatusResponse(sent.delivered(),
                sent.transportConfigured(), sent.transport(), verificationMessage(sent));
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken()).toString())
                .body(ApiResponse.ok(new TokenResponse(session.accessToken(), "Bearer",
                        session.expiresInSeconds(), UserResponse.from(session.user()), verification)));
    }

    private String verificationMessage(EmailVerificationService.SendResult result) {
        if (!result.transportConfigured()) {
            return "Email delivery is not configured on this deployment, so no code was sent. "
                    + "Set RESEND_API_KEY and EMAIL_FROM, or ask the operator to.";
        }
        return result.delivered()
                ? "Verification code sent. Check the inbox (and spam) for that address."
                : "The email service rejected the message. Check EMAIL_FROM is a verified domain in Resend.";
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthService.Session session = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken()).toString())
                .body(ApiResponse.ok(toResponse(session)));
    }

    /** "Continue with Google": exchanges a Google ID token for our own session. */
    @PostMapping("/oauth/google")
    public ResponseEntity<ApiResponse<TokenResponse>> google(@Valid @RequestBody GoogleLoginRequest request) {
        GoogleAuthService.GoogleIdentity identity = googleAuthService.verify(request.idToken());
        AppUser user = googleAuthService.upsert(identity);
        AuthService.Session session = authService.sessionFor(user);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken()).toString())
                .body(ApiResponse.ok(toResponse(session)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<TokenResponse>> refresh(HttpServletRequest request) {
        String rawToken = readRefreshCookie(request);
        AuthService.Session session = authService.refresh(rawToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken()).toString())
                .body(ApiResponse.ok(toResponse(session)));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request) {
        authService.logout(readRefreshCookie(request));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
                .body(ApiResponse.ok(null));
    }

    @PostMapping("/verify-email")
    public ApiResponse<UserResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return ApiResponse.ok(emailVerificationService.verify(request.token()));
    }

    @PostMapping("/verify-email/otp")
    public ApiResponse<UserResponse> verifyEmailWithOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return ApiResponse.ok(emailVerificationService.verifyOtp(request.email(), request.otp()));
    }

    @PostMapping("/resend-verification")
    public ApiResponse<VerificationStatusResponse> resendVerification(
            @AuthenticationPrincipal UserPrincipal principal) {
        EmailVerificationService.SendResult result = emailVerificationService.resend(
                new EmailVerificationService.UUIDHolder(principal.id()));
        String message = result.transportConfigured()
                ? (result.delivered()
                    ? "Verification email sent. Check your inbox."
                    : "The email service rejected the message. Please try again shortly.")
                : "Email delivery is not configured on this deployment. Ask the operator to set RESEND_API_KEY.";
        return ApiResponse.ok(new VerificationStatusResponse(result.delivered(),
                result.transportConfigured(), result.transport(), message));
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(userService.getProfile(principal.id()));
    }

    private TokenResponse toResponse(AuthService.Session session) {
        return new TokenResponse(session.accessToken(), "Bearer", session.expiresInSeconds(),
                UserResponse.from(session.user()));
    }

    private String readRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (securityProperties.refreshCookieName().equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private ResponseCookie refreshCookie(String token) {
        Duration ttl = securityProperties.refreshTokenTtl() == null
                ? Duration.ofDays(7)
                : securityProperties.refreshTokenTtl();
        return ResponseCookie.from(securityProperties.refreshCookieName(), token)
                .httpOnly(true)
                .secure(securityProperties.refreshCookieSecure())
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(ttl)
                .build();
    }

    private ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(securityProperties.refreshCookieName(), "")
                .httpOnly(true)
                .secure(securityProperties.refreshCookieSecure())
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(Duration.ZERO)
                .build();
    }
}
