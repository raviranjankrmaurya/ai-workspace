package com.ratvic.auth;

import com.ratvic.auth.email.EmailSender;
import com.ratvic.cache.CacheService;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.RateLimitExceededException;
import com.ratvic.config.EmailProperties;
import com.ratvic.user.AppUser;
import com.ratvic.user.UserRepository;
import com.ratvic.user.dto.UserResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration TOKEN_TTL = Duration.ofHours(24);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final UserRepository userRepository;
    private final EmailSender emailSender;
    private final EmailProperties emailProperties;
    private final CacheService cacheService;

    public EmailVerificationService(UserRepository userRepository, EmailSender emailSender,
                                    EmailProperties emailProperties, CacheService cacheService) {
        this.userRepository = userRepository;
        this.emailSender = emailSender;
        this.emailProperties = emailProperties;
        this.cacheService = cacheService;
    }

    public record SendResult(boolean delivered, boolean transportConfigured, String transport) {
    }

    /** Issues a token and emails the verification link. Never throws for delivery problems. */
    @Transactional
    public SendResult send(AppUser user) {
        AppUser managed = userRepository.findById(user.getId())
                .orElseThrow(() -> new BadRequestException("User not found."));
        String token = randomToken();
        managed.setVerificationTokenHash(sha256(token));
        managed.setVerificationExpiresAt(Instant.now().plus(TOKEN_TTL));
        managed.setVerificationSentAt(Instant.now());
        userRepository.save(managed);

        String link = emailProperties.appUrlOrDefault() + "/verify-email?token=" + token;
        String html = """
                <div style="font-family:Inter,system-ui,sans-serif;max-width:520px;margin:0 auto;padding:28px;
                            border:1px solid #DADCE0;border-radius:18px;color:#121317">
                  <h2 style="margin:0 0 8px;font-weight:500">Confirm your email</h2>
                  <p style="color:#45474D;font-size:14px;line-height:1.6;margin:0 0 20px">
                    Welcome to Ratvic. Confirm %s to finish setting up your workspace. The link expires in 24 hours.
                  </p>
                  <p style="margin:0 0 22px">
                    <a href="%s" style="background:#121317;color:#fff;text-decoration:none;padding:11px 20px;
                       border-radius:999px;font-size:14px;display:inline-block">Verify email</a>
                  </p>
                  <p style="color:#757984;font-size:12px;margin:0">If the button does not work, open: %s</p>
                </div>
                """.formatted(managed.getEmail(), link, link);
        String text = "Confirm your email for Ratvic: " + link + " (valid for 24 hours)";

        boolean delivered = false;
        try {
            emailSender.send(managed.getEmail(), "Confirm your Ratvic email", html, text);
            delivered = emailSender.isConfigured();
        } catch (RuntimeException ex) {
            log.warn("Verification email delivery failed for {}: {}", managed.getEmail(), ex.getMessage());
        }
        return new SendResult(delivered, emailSender.isConfigured(), emailSender.describe());
    }

    /** Re-sends the link, at most once a minute per user. */
    @Transactional
    public SendResult resend(UUIDHolder holder) {
        String key = "verify-resend:" + holder.userId();
        if (cacheService.get(key, String.class).isPresent()) {
            throw new RateLimitExceededException(
                    "A verification email was sent moments ago. Please wait a minute before trying again.");
        }
        AppUser user = userRepository.findById(holder.userId())
                .orElseThrow(() -> new BadRequestException("User not found."));
        if (user.isEmailVerified()) {
            throw new BadRequestException("This email is already verified.");
        }
        SendResult result = send(user);
        cacheService.put(key, "sent", RESEND_COOLDOWN);
        return result;
    }

    public record UUIDHolder(java.util.UUID userId) {
    }

    @Transactional
    public UserResponse verify(String token) {
        if (token == null || token.isBlank()) {
            throw new BadRequestException("A verification token is required.");
        }
        AppUser user = userRepository.findByVerificationTokenHash(sha256(token.trim()))
                .orElseThrow(() -> new BadRequestException("That verification link is not valid."));
        if (user.getVerificationExpiresAt() == null || user.getVerificationExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("That verification link has expired. Request a new one.");
        }
        user.setEmailVerified(true);
        user.setVerificationTokenHash(null);
        user.setVerificationExpiresAt(null);
        userRepository.save(user);
        return UserResponse.from(user);
    }

    public boolean transportConfigured() {
        return emailSender.isConfigured();
    }

    public String transport() {
        return emailSender.describe();
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
