package com.ratvic.artifacts;

import com.ratvic.config.SecurityProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Signs short-lived, query-string tokens for artifact bytes.
 *
 * <p>Browsers cannot attach an Authorization header to an {@code <img>}, {@code <iframe>} or
 * {@code <video>} request, so the content endpoint accepts a signed link instead. The token binds
 * the artifact id, the owner and an expiry, and is verified with HMAC-SHA256.</p>
 */
@Component
public class ArtifactLinkSigner {

    private static final String SALT = "ratvic-artifact-link-v1";

    private final byte[] key;

    public ArtifactLinkSigner(SecurityProperties properties) {
        this.key = (SALT + ":" + properties.jwtSecret()).getBytes(StandardCharsets.UTF_8);
    }

    public record SignedLink(UUID artifactId, UUID userId, long expiresAtEpochSeconds) {
    }

    /**
     * Produces a URL-safe token: the pipe-delimited payload plus its HMAC, base64url encoded, so it
     * can be dropped straight into a query string without escaping.
     */
    public String sign(UUID artifactId, UUID userId, Instant expiresAt) {
        String payload = artifactId + "|" + userId + "|" + expiresAt.getEpochSecond();
        String raw = payload + "|" + hmac(payload);
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public Optional<SignedLink> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String decoded;
        try {
            decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
        String[] parts = decoded.split("\\|");
        if (parts.length != 4) {
            return Optional.empty();
        }
        String payload = parts[0] + "|" + parts[1] + "|" + parts[2];
        if (!constantTimeEquals(hmac(payload), parts[3])) {
            return Optional.empty();
        }
        try {
            long expires = Long.parseLong(parts[2]);
            if (Instant.now().getEpochSecond() > expires) {
                return Optional.empty();
            }
            return Optional.of(new SignedLink(UUID.fromString(parts[0]), UUID.fromString(parts[1]), expires));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private String hmac(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC is unavailable", ex);
        }
    }

    private boolean constantTimeEquals(String a, String b) {
        byte[] left = a.getBytes(StandardCharsets.UTF_8);
        byte[] right = b.getBytes(StandardCharsets.UTF_8);
        if (left.length != right.length) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < left.length; i++) {
            diff |= left[i] ^ right[i];
        }
        return diff == 0;
    }
}
