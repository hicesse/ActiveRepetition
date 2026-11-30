package com.hicesse.activerepetition.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * Pure version-gating policy for Active Repetition.
 * Evaluates whether the running app version is up to date, has an optional update,
 * or must be updated before continuing.
 */
public final class UpdatePolicy {

    public static final String DEFAULT_RELEASES_URL =
            "https://github.com/hicesse/ActiveRepetition/releases/latest";

    private static final String ALLOWED_HOST = "github.com";
    private static final String ALLOWED_REPO_PATH = "/hicesse/ActiveRepetition";

    public enum Status {
        UP_TO_DATE,
        OPTIONAL_UPDATE,
        FORCE_UPDATE
    }

    public static final class Config {
        public final long minVersionCode;
        public final long latestVersionCode;
        @NonNull
        public final String latestVersionName;
        @NonNull
        public final String updateUrl;
        @NonNull
        public final String updateMessage;

        public Config(
                long minVersionCode,
                long latestVersionCode,
                @Nullable String latestVersionName,
                @Nullable String updateUrl,
                @Nullable String updateMessage
        ) {
            this.minVersionCode = Math.max(0L, minVersionCode);
            this.latestVersionCode = Math.max(0L, latestVersionCode);
            this.latestVersionName = latestVersionName != null ? latestVersionName.trim() : "";
            this.updateUrl = sanitizeUpdateUrl(updateUrl);
            this.updateMessage = updateMessage != null ? updateMessage.trim() : "";
        }
    }

    private UpdatePolicy() {}

    /**
     * Evaluates the running versionCode against the remote/cached update config.
     *
     * Rules:
     * - If minVersionCode > 0 and currentVersionCode < minVersionCode -> FORCE_UPDATE
     * - Else if latestVersionCode > 0 and currentVersionCode < latestVersionCode -> OPTIONAL_UPDATE
     * - Otherwise -> UP_TO_DATE
     */
    @NonNull
    public static Status evaluate(long currentVersionCode, @Nullable Config config) {
        if (config == null) {
            return Status.UP_TO_DATE;
        }
        if (config.minVersionCode > 0 && currentVersionCode < config.minVersionCode) {
            return Status.FORCE_UPDATE;
        }
        if (config.latestVersionCode > 0 && currentVersionCode < config.latestVersionCode) {
            return Status.OPTIONAL_UPDATE;
        }
        return Status.UP_TO_DATE;
    }

    /**
     * Restricts update URLs to the official ActiveRepetition GitHub repository over HTTPS.
     * Falls back to {@link #DEFAULT_RELEASES_URL} on any untrusted or malformed input.
     */
    @NonNull
    public static String sanitizeUpdateUrl(@Nullable String rawUrl) {
        if (rawUrl == null) {
            return DEFAULT_RELEASES_URL;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) {
            return DEFAULT_RELEASES_URL;
        }
        try {
            URI uri = new URI(trimmed);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            String path = uri.getRawPath();
            if (scheme == null || !"https".equalsIgnoreCase(scheme)) {
                return DEFAULT_RELEASES_URL;
            }
            if (host == null || !ALLOWED_HOST.equals(host.toLowerCase(Locale.US))) {
                return DEFAULT_RELEASES_URL;
            }
            if (uri.getUserInfo() != null || uri.getPort() != -1) {
                return DEFAULT_RELEASES_URL;
            }
            if (path == null || path.contains("..") || path.contains("\\")) {
                return DEFAULT_RELEASES_URL;
            }
            boolean exactRepo = ALLOWED_REPO_PATH.equals(path);
            boolean underRepo = path.startsWith(ALLOWED_REPO_PATH + "/");
            if (!exactRepo && !underRepo) {
                return DEFAULT_RELEASES_URL;
            }
            return trimmed;
        } catch (URISyntaxException e) {
            return DEFAULT_RELEASES_URL;
        }
    }

    /**
     * Parses a Firestore numeric or string version code into a non-negative long.
     */
    public static long parseVersionCode(@Nullable Object raw) {
        if (raw instanceof Number) {
            double value = ((Number) raw).doubleValue();
            if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) {
                return 0L;
            }
            return (long) value;
        }
        if (raw instanceof String) {
            String trimmed = ((String) raw).trim();
            if (trimmed.isEmpty()) {
                return 0L;
            }
            try {
                long parsed = Long.parseLong(trimmed);
                return Math.max(0L, parsed);
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        return 0L;
    }

    /**
     * Formats a version name with a leading 'v' if non-empty (e.g. "2.4.0" -> "v2.4.0").
     */
    @NonNull
    public static String formatVersionLabel(@Nullable String versionName) {
        if (versionName == null) {
            return "";
        }
        String trimmed = versionName.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        if (trimmed.startsWith("v") || trimmed.startsWith("V")) {
            return "v" + trimmed.substring(1);
        }
        return "v" + trimmed;
    }
}
