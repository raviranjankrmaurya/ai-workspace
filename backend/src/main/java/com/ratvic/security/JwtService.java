package com.ratvic.security;

import com.ratvic.config.SecurityProperties;
import com.ratvic.user.AppUser;
import com.ratvic.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey key;
    private final Duration accessTokenTtl;

    public JwtService(SecurityProperties properties) {
        // A value pasted from a dashboard often carries a trailing newline or spaces.
        String secret = properties.jwtSecret() == null ? "" : properties.jwtSecret().trim();
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("""

                    JWT_SECRET is missing, empty or shorter than 32 bytes, so access tokens cannot be signed.
                    An empty environment variable counts as missing.

                    1. Generate a value (any machine with openssl):
                         openssl rand -base64 48
                    2. Render: Dashboard -> your service -> Environment -> Add Environment Variable
                         JWT_SECRET = <the value>
                       Then save; the service restarts automatically.
                    3. Docker Compose / local: put it in .env
                         JWT_SECRET=<the value>

                    APP_ENCRYPTION_KEY has the same rule (32+ bytes); without it, keys are derived from
                    JWT_SECRET, so changing JWT_SECRET later invalidates users' stored provider keys.
                    """);
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenTtl = properties.accessTokenTtl() == null ? Duration.ofMinutes(15) : properties.accessTokenTtl();
    }

    public String issueAccessToken(AppUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .signWith(key)
                .compact();
    }

    public long accessTokenTtlSeconds() {
        return accessTokenTtl.toSeconds();
    }

    public Optional<UserPrincipal> parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return Optional.of(new UserPrincipal(
                    UUID.fromString(claims.getSubject()),
                    claims.get("email", String.class),
                    Role.valueOf(claims.get("role", String.class))));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
