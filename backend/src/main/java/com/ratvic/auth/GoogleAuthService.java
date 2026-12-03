package com.ratvic.auth;

import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.UnauthorizedException;
import com.ratvic.user.AppUser;
import com.ratvic.user.Role;
import com.ratvic.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * "Continue with Google": the browser hands us a Google ID token, we validate it with Google's own
 * tokeninfo endpoint (audience + issuer + expiry) and then sign the user in with our own tokens.
 *
 * <p>Disabled unless {@code GOOGLE_CLIENT_ID} is set, and the API says so plainly instead of pretending.</p>
 */
@Service
public class GoogleAuthService {

    private static final Logger log = LoggerFactory.getLogger(GoogleAuthService.class);
    private static final String TOKENINFO = "https://oauth2.googleapis.com/tokeninfo";

    private final UserRepository userRepository;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String clientId;

    public GoogleAuthService(UserRepository userRepository, ObjectMapper objectMapper,
                             @Value("${app.oauth.google.client-id:}") String clientId) {
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.clientId = clientId;
        this.webClient = WebClient.builder().baseUrl(TOKENINFO).build();
    }

    public boolean configured() {
        return clientId != null && !clientId.isBlank();
    }

    public record GoogleIdentity(String email, String name, boolean emailVerified) {
    }

    /** Validates the ID token with Google and returns the identity it asserts. */
    public GoogleIdentity verify(String idToken) {
        if (!configured()) {
            throw new BadRequestException(
                    "Google sign-in is not configured on this deployment. Set GOOGLE_CLIENT_ID.");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new UnauthorizedException("A Google ID token is required.");
        }
        String body;
        try {
            body = webClient.get()
                    .uri(uri -> uri.queryParam("id_token", idToken).build())
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(10))
                    .block();
        } catch (RuntimeException ex) {
            log.warn("Google tokeninfo call failed: {}", ex.getMessage());
            throw new UnauthorizedException("Google could not verify that sign-in. Try again.");
        }
        JsonNode claims;
        try {
            claims = objectMapper.readTree(body == null ? "{}" : body);
        } catch (Exception ex) {
            throw new UnauthorizedException("Google returned an unreadable response.");
        }
        if (claims.has("error_description") || !claims.has("email")) {
            throw new UnauthorizedException("That Google token is not valid.");
        }
        String audience = claims.path("aud").asText("");
        if (!audience.equals(clientId)) {
            throw new UnauthorizedException("That Google token was issued for another application.");
        }
        String issuer = claims.path("iss").asText("");
        if (!issuer.equals("accounts.google.com") && !issuer.equals("https://accounts.google.com")) {
            throw new UnauthorizedException("Unexpected Google token issuer.");
        }
        long expiresAt = claims.path("exp").asLong(0);
        if (expiresAt > 0 && Instant.ofEpochSecond(expiresAt).isBefore(Instant.now())) {
            throw new UnauthorizedException("That Google token has expired.");
        }
        boolean emailVerified = "true".equalsIgnoreCase(claims.path("email_verified").asText("false"));
        String email = claims.path("email").asText("").trim().toLowerCase();
        if (email.isBlank()) {
            throw new UnauthorizedException("Google did not return an email address.");
        }
        String name = claims.path("name").asText("");
        return new GoogleIdentity(email, name.isBlank() ? email.split("@")[0] : name, emailVerified);
    }

    /** Finds the account for this Google email, creating one on first sign-in. */
    @Transactional
    public AppUser upsert(GoogleIdentity identity) {
        return userRepository.findByEmailIgnoreCase(identity.email()).orElseGet(() -> {
            AppUser user = new AppUser(identity.email(),
                    // unusable local password: this account signs in through Google only
                    "{google}" + UUID.randomUUID(),
                    identity.name(), Role.USER);
            user.setEmailVerified(identity.emailVerified());
            return userRepository.save(user);
        });
    }
}
