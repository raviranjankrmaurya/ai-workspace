package com.ratvic.auth;

import com.ratvic.auth.dto.LoginRequest;
import com.ratvic.auth.dto.RegisterRequest;
import com.ratvic.common.exception.ConflictException;
import com.ratvic.common.exception.UnauthorizedException;
import com.ratvic.config.SecurityProperties;
import com.ratvic.security.JwtService;
import com.ratvic.user.AppUser;
import com.ratvic.user.Role;
import com.ratvic.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecurityProperties securityProperties;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       SecurityProperties securityProperties) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.securityProperties = securityProperties;
    }

    public record Session(String accessToken, String refreshToken, long expiresInSeconds, AppUser user) {
    }

    @Transactional
    public Session register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists.");
        }
        String displayName = request.displayName() == null || request.displayName().isBlank()
                ? email.substring(0, email.indexOf('@'))
                : request.displayName().trim();
        AppUser user = new AppUser(email, passwordEncoder.encode(request.password()), displayName, Role.USER);
        user.setUsername(assignUsername(request.username(), email));
        // save() merges when the id is pre-assigned, so keep the managed instance: the caller
        // (verification email) needs populated timestamps.
        AppUser saved = userRepository.save(user);
        return issueSession(saved);
    }

    @Transactional
    public Session login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Optional<AppUser> candidate = userRepository.findByEmailIgnoreCase(email);
        // Always run a hash comparison to keep the response time consistent.
        String hash = candidate.map(AppUser::getPasswordHash)
                .orElse("$2a$12$0000000000000000000000000000000000000000000000000000");
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (candidate.isEmpty() || !matches) {
            throw new UnauthorizedException("Invalid email or password.");
        }
        return issueSession(candidate.get());
    }

    @Transactional
    public Session refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Refresh token is missing.");
        }
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .orElseThrow(() -> new UnauthorizedException("Refresh token is invalid."));
        if (!stored.isActive()) {
            throw new UnauthorizedException("Refresh token is expired or revoked.");
        }
        stored.revoke();
        refreshTokenRepository.save(stored);
        AppUser user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Account no longer exists."));
        return issueSession(user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(hash(rawRefreshToken)).ifPresent(token -> {
            token.revoke();
            refreshTokenRepository.save(token);
        });
    }

    /** Issues a session for an already-authenticated user (used by OAuth sign-in). */
    @Transactional
    public Session sessionFor(AppUser user) {
        return issueSession(user);
    }

    /** Honours the requested handle, otherwise derives one from the email and makes it unique. */
    private String assignUsername(String requested, String email) {
        if (requested != null && !requested.isBlank()) {
            String candidate = com.ratvic.user.UsernamePolicy.normalise(requested);
            if (userRepository.existsByUsernameIgnoreCase(candidate)) {
                throw new ConflictException("That username is already taken.");
            }
            return candidate;
        }
        for (int attempt = 0; attempt < 50; attempt++) {
            String candidate = com.ratvic.user.UsernamePolicy.suggest(email, attempt);
            if (!userRepository.existsByUsernameIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return com.ratvic.user.UsernamePolicy.suggest(email, (int) (System.nanoTime() % 10_000));
    }

    private Session issueSession(AppUser user) {
        String accessToken = jwtService.issueAccessToken(user);
        String rawRefreshToken = generateRefreshToken();
        Duration ttl = securityProperties.refreshTokenTtl() == null
                ? Duration.ofDays(7)
                : securityProperties.refreshTokenTtl();
        refreshTokenRepository.save(new RefreshToken(user.getId(), hash(rawRefreshToken), Instant.now().plus(ttl)));
        return new Session(accessToken, rawRefreshToken, jwtService.accessTokenTtlSeconds(), user);
    }

    private String generateRefreshToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    public static UUID parseUserId(String raw) {
        return UUID.fromString(raw);
    }
}
