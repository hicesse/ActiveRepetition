package com.hicesse.activerepetition.ui.auth;

import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure validator restricting sign-in to personal @gmail.com addresses.
 */
public final class GmailValidator {

    private static final Pattern ALLOWED_GMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@gmail\\.com$");

    private GmailValidator() {}

    /**
     * Returns true iff {@code email} (trimmed and lowercased using Locale.US)
     * matches {@code ^[^@\s]+@gmail\.com$}. Rejects {@code googlemail.com},
     * lookalike subdomains, internal whitespace, missing '@', and empty input.
     */
    public static boolean isAllowedGmail(@Nullable String email) {
        if (email == null) {
            return false;
        }
        String normalized = email.trim().toLowerCase(Locale.US);
        return ALLOWED_GMAIL_PATTERN.matcher(normalized).matches();
    }
}
