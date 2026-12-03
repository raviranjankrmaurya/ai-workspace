package com.ratvic.user;

import com.ratvic.common.exception.BadRequestException;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Public handles: lowercase letters, digits and underscore; a small reserved list. */
public final class UsernamePolicy {

    private static final Pattern PATTERN = Pattern.compile("^[a-z0-9_]{3,30}$");
    private static final Set<String> RESERVED = Set.of(
            "ratvic", "admin", "administrator", "root", "support", "system", "api", "help", "me", "you",
            "settings", "login", "register", "chat", "search", "discover", "artifacts", "null", "undefined");

    private UsernamePolicy() {
    }

    public static String normalise(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("A username is required.");
        }
        String value = raw.trim().toLowerCase(Locale.ROOT).replaceFirst("^@", "");
        if (!PATTERN.matcher(value).matches()) {
            throw new BadRequestException(
                    "Usernames use 3-30 characters: lowercase letters, digits or underscore.");
        }
        if (RESERVED.contains(value)) {
            throw new BadRequestException("That username is reserved.");
        }
        return value;
    }

    /** Builds a valid handle from an email local part when the user does not pick one. */
    public static String suggest(String email, int attempt) {
        String base = email == null ? "user" : email.split("@")[0];
        String cleaned = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
        if (cleaned.length() < 3) {
            cleaned = "user" + cleaned;
        }
        if (cleaned.length() > 26) {
            cleaned = cleaned.substring(0, 26);
        }
        return attempt == 0 ? cleaned : cleaned + "_" + attempt;
    }
}
