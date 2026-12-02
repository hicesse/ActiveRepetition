package com.hicesse.activerepetition.ai;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.BuildConfig;

import java.net.URI;
import java.util.Locale;

/**
 * Local cache of optional Card #00 remote config fields read from Firestore {@code app_config/android}
 * (piggybacked onto AppUpdateChecker with zero extra Firestore reads).
 *
 * Supports:
 * - {@code ai_enabled} (boolean, default true): remote kill-switch.
 * - {@code ai_proxy_url} (string, optional HTTPS URL): lets the owner migrate to a new Cloudflare
 *   account or custom domain without forcing an immediate APK rebuild.
 */
public final class ArchivistConfigPreferences {
    private static final String PREFS_NAME = "ar_card00_config";
    private static final String KEY_AI_ENABLED = "ai_enabled";
    private static final String KEY_AI_PROXY_URL = "ai_proxy_url";

    private ArchivistConfigPreferences() {}

    @NonNull
    private static SharedPreferences prefs(@NonNull Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static void saveRemoteConfig(
            @NonNull Context context,
            boolean aiEnabled,
            @Nullable String rawProxyUrl
    ) {
        String sanitized = sanitizeProxyUrlOrEmpty(rawProxyUrl);
        prefs(context).edit()
                .putBoolean(KEY_AI_ENABLED, aiEnabled)
                .putString(KEY_AI_PROXY_URL, sanitized)
                .apply();
    }

    public static boolean isAiEnabled(@NonNull Context context) {
        return prefs(context).getBoolean(KEY_AI_ENABLED, true);
    }

    @NonNull
    public static String getProxyBaseUrl(@NonNull Context context) {
        String override = prefs(context).getString(KEY_AI_PROXY_URL, "");
        return resolveProxyBaseUrl(override, BuildConfig.CARD00_PROXY_URL);
    }

    /**
     * Pure JVM helper: resolves an optional HTTPS override URL against the compiled default.
     */
    @NonNull
    public static String resolveProxyBaseUrl(@Nullable String overrideUrl, @NonNull String fallbackUrl) {
        String cleanOverride = sanitizeProxyUrlOrEmpty(overrideUrl);
        if (!cleanOverride.isEmpty()) {
            return cleanOverride;
        }
        String cleanFallback = sanitizeProxyUrlOrEmpty(fallbackUrl);
        return cleanFallback.isEmpty() ? fallbackUrl : cleanFallback;
    }

    /**
     * Validates an HTTPS proxy base URL and strips any trailing slash or path segments beyond base.
     * Rejects non-HTTPS schemes, localhost/loopback, userinfo, queries, or malformed URIs.
     */
    @NonNull
    public static String sanitizeProxyUrlOrEmpty(@Nullable String rawUrl) {
        if (rawUrl == null) return "";
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) return "";

        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || !"https".equals(scheme.toLowerCase(Locale.US))) {
                return "";
            }
            if (host == null || host.trim().isEmpty()) {
                return "";
            }
            String lowerHost = host.toLowerCase(Locale.US);
            if ("localhost".equals(lowerHost) || lowerHost.startsWith("127.") || !lowerHost.contains(".")) {
                return "";
            }
            if (uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null) {
                return "";
            }

            String path = uri.getRawPath();
            if (path == null || "/".equals(path)) {
                path = "";
            } else {
                while (path.endsWith("/")) {
                    path = path.substring(0, path.length() - 1);
                }
            }
            int port = uri.getPort();
            String portPart = (port > 0 && port != 443) ? (":" + port) : "";
            return "https://" + lowerHost + portPart + path;
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }
}
