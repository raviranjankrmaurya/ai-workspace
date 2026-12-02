package com.ratvic.auth;

import com.ratvic.auth.dto.LoginRequest;
import com.ratvic.auth.dto.RegisterRequest;
import com.ratvic.auth.dto.TokenResponse;
import com.ratvic.common.api.ApiResponse;
import com.ratvic.config.SecurityProperties;
import com.ratvic.security.UserPrincipal;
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

    public AuthController(AuthService authService,
                          UserService userService,
                          SecurityProperties securityProperties) {
        this.authService = authService;
        this.userService = userService;
        this.securityProperties = securityProperties;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<TokenResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthService.Session session = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken()).toString())
                .body(ApiResponse.ok(toResponse(session)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthService.Session session = authService.login(request);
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
