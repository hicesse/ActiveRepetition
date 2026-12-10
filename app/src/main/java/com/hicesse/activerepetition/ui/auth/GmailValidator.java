package com.hicesse.activerepetition.ui.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure validator admitting verified Google Accounts (personal Gmail, Googlemail, university,
 * and Google Workspace) while blocking known disposable / throwaway / spam email domains.
 */
public final class GmailValidator {

    /**
     * Canonical 29-domain disposable / throwaway email denylist synced across Android,
     * Cloudflare Worker (firebaseAuth.js), and Firestore security rules.
     */
    public static final Set<String> DISPOSABLE_DOMAINS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "10minutemail.com",
                    "10minutemail.net",
                    "burnermail.io",
                    "discard.email",
                    "dispostable.com",
                    "fakeinbox.com",
                    "getairmail.com",
                    "getnada.com",
                    "guerrillamail.com",
                    "guerrillamail.net",
                    "guerrillamail.org",
                    "harakirimail.com",
                    "maildrop.cc",
                    "mailesia.com",
                    "mailinator.com",
                    "mailnesia.com",
                    "mohmal.com",
                    "mytemp.email",
                    "sharklasers.com",
                    "spam4.me",
                    "temp-mail.io",
                    "temp-mail.org",
                    "tempmail.com",
                    "tempmailo.com",
                    "throwawaymail.com",
                    "trashmail.com",
                    "yopmail.com",
                    "yopmail.fr",
                    "yopmail.net"
            ))
    );

    private static final int MIN_EMAIL_LENGTH = 5;
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final Pattern DOMAIN_LABEL_PATTERN =
            Pattern.compile("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$");
    private static final Pattern TLD_PATTERN = Pattern.compile("^[a-z]{2,}$");

    private GmailValidator() {
    }

    /**
     * Returns true iff {@code email} has valid syntax, no internal whitespace, valid DNS domain
     * labels with a >=2-char alphabetic TLD, and is neither an exact match nor a subdomain of
     * {@link #DISPOSABLE_DOMAINS}. Normalized with {@link Locale#US} to prevent Turkish-locale
     * dotless-i denylist bypasses.
     */
    public static boolean isAllowedGoogleEmail(@Nullable String email) {
        if (email == null) {
            return false;
        }
        String normalized = email.trim().toLowerCase(Locale.US);
        int len = normalized.length();
        if (len < MIN_EMAIL_LENGTH || len > MAX_EMAIL_LENGTH) {
            return false;
        }
        for (int i = 0; i < len; i++) {
            if (Character.isWhitespace(normalized.charAt(i))) {
                return false;
            }
        }

        int atIdx = normalized.indexOf('@');
        if (atIdx <= 0 || atIdx != normalized.lastIndexOf('@') || atIdx == len - 1) {
            return false;
        }

        String local = normalized.substring(0, atIdx);
        String domain = normalized.substring(atIdx + 1);
        if (local.isEmpty() || domain.isEmpty()) {
            return false;
        }

        String[] labels = domain.split("\\.", -1);
        if (labels.length < 2) {
            return false;
        }
        for (String label : labels) {
            if (!DOMAIN_LABEL_PATTERN.matcher(label).matches()) {
                return false;
            }
        }
        String tld = labels[labels.length - 1];
        if (!TLD_PATTERN.matcher(tld).matches()) {
            return false;
        }

        return !isDisposableDomain(domain);
    }

    /**
     * Backward-compatible alias preserved for existing callers; delegates to
     * {@link #isAllowedGoogleEmail(String)} under v2.5.0 F7 policy.
     */
    public static boolean isAllowedGmail(@Nullable String email) {
        return isAllowedGoogleEmail(email);
    }

    private static boolean isDisposableDomain(@NonNull String normalizedDomain) {
        for (String blocked : DISPOSABLE_DOMAINS) {
            if (normalizedDomain.equals(blocked) || normalizedDomain.endsWith("." + blocked)) {
                return true;
            }
        }
        return false;
    }
}
