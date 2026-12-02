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

    public record SendResult(boolean delivered, boolean transportConfigured, String transport, String detail) {
    }

    /** Issues a token and emails the verification link. Never throws for delivery problems. */
    @Transactional
    public SendResult send(AppUser user) {
        AppUser managed = userRepository.findById(user.getId())
                .orElseThrow(() -> new BadRequestException("User not found."));
        String token = randomToken();
        String otp = randomOtp();
        managed.setVerificationTokenHash(sha256(token));
        managed.setVerificationOtpHash(sha256(otp));
        managed.setVerificationExpiresAt(Instant.now().plus(TOKEN_TTL));
        managed.setVerificationSentAt(Instant.now());
        userRepository.save(managed);

        String link = emailProperties.appUrlOrDefault() + "/verify-email?token=" + token;
        String html = """
                <div style="font-family:Inter,system-ui,sans-serif;max-width:520px;margin:0 auto;padding:28px;
                            border:1px solid #DADCE0;border-radius:18px;color:#121317">
                  <h2 style="margin:0 0 8px;font-weight:500">Confirm your email</h2>
                  <p style="color:#45474D;font-size:14px;line-height:1.6;margin:0 0 18px">
                    Welcome to Ratvic. Confirm %s to finish setting up your workspace.
                  </p>
                  <p style="color:#757984;font-size:12px;margin:0 0 6px">Your verification code</p>
                  <p style="margin:0 0 18px;font-size:30px;letter-spacing:8px;font-weight:600">%s</p>
                  <p style="margin:0 0 20px">
                    <a href="%s" style="background:#121317;color:#fff;text-decoration:none;padding:11px 20px;
                       border-radius:999px;font-size:14px;display:inline-block">Verify email</a>
                  </p>
                  <p style="color:#757984;font-size:12px;line-height:1.6;margin:0">
                    Code or link, either works. Both expire in 24 hours. If you did not create this account,
                    ignore this email. Link: %s
                  </p>
                </div>
                """.formatted(managed.getEmail(), otp, link, link);
        String text = "Your Ratvic verification code: " + otp + "\n"
                + "Or open this link: " + link + "\n(valid for 24 hours)";

        boolean delivered = false;
        String detail = null;
        try {
            emailSender.send(managed.getEmail(), "Confirm your Ratvic email", html, text);
            delivered = emailSender.isConfigured();
        } catch (RuntimeException ex) {
            // Keep the transport's own words: "domain is not verified" is actionable, "failed" is not.
            detail = ex.getMessage();
            log.warn("Verification email delivery failed for {}: {}", managed.getEmail(), detail);
        }
        return new SendResult(delivered, emailSender.isConfigured(), emailSender.describe(), detail);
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
        user.setVerificationOtpHash(null);
        user.setVerificationExpiresAt(null);
        userRepository.save(user);
        return UserResponse.from(user);
    }

    /**
     * Verifies with the six-digit code from the email. The email address scopes the lookup so a code
     * only ever matches the account it was sent to.
     */
    @Transactional
    public UserResponse verifyOtp(String email, String otp) {
        if (email == null || email.isBlank() || otp == null || otp.isBlank()) {
            throw new BadRequestException("Enter the email address and the six-digit code.");
        }
        String code = otp.replaceAll("\\s", "");
        if (!code.matches("\\d{6}")) {
            throw new BadRequestException("The code is six digits.");
        }
        AppUser user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new BadRequestException("That code is not valid."));
        if (user.isEmailVerified()) {
            throw new BadRequestException("This email is already verified.");
        }
        if (user.getVerificationOtpHash() == null || user.getVerificationExpiresAt() == null
                || user.getVerificationExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("That code has expired. Request a new email.");
        }
        if (!MessageDigest.isEqual(
                user.getVerificationOtpHash().getBytes(StandardCharsets.UTF_8),
                sha256(code).getBytes(StandardCharsets.UTF_8))) {
            throw new BadRequestException("That code is not valid.");
        }
        user.setEmailVerified(true);
        user.setVerificationTokenHash(null);
        user.setVerificationOtpHash(null);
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

    private String randomOtp() {
        return String.valueOf(100000 + RANDOM.nextInt(900000));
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
