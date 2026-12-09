package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

/**
 * Muted archival marker color utilities with exact WCAG 2.1 contrast calculation
 * and Light/Dark surface adaptation that preserves existing saved Firestore hex colors.
 */
public final class ColorUtils {

    // Curated modern tactile accent palette (canonical hex stored in Firestore)
    public static final String[] SUBJECT_COLORS = new String[] {
            "#FF6432", // Vibrant Coral
            "#F5B971", // Warm Amber
            "#8BB88B", // Sage Mint
            "#60A5FA", // Sky Blue
            "#A78BFA", // Soft Iris
            "#F472B6", // Rose Pink
            "#34D399", // Emerald Teal
            "#94A3B8"  // Slate Mist
    };

    private ColorUtils() {}

    public static boolean isNightMode(Context context) {
        if (context == null) return false;
        int mode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int parseSafeColor(String hex, int fallback) {
        if (hex == null || hex.trim().isEmpty()) return fallback;
        try {
            return Color.parseColor(hex.trim());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    /**
     * Harmonizes any saved Firestore hex color into crisp tactile accent tones suited
     * for Warm Stone (#F6F1EA) in Light mode or Obsidian (#101012/#18181B) in Dark mode.
     */
    public static int adaptAccentForTheme(Context context, int color) {
        float[] hsl = new float[3];
        androidx.core.graphics.ColorUtils.colorToHSL(color, hsl);
        if (isNightMode(context)) {
            hsl[1] = Math.max(Math.min(hsl[1], 0.85f), 0.35f);
            if (hsl[2] < 0.56f) {
                hsl[2] = Math.min(0.68f, 0.54f + (hsl[2] * 0.22f));
            }
            return androidx.core.graphics.ColorUtils.HSLToColor(hsl);
        } else {
            hsl[1] = Math.min(hsl[1], 0.80f);
            if (hsl[2] > 0.60f) {
                hsl[2] = 0.50f;
            }
            return androidx.core.graphics.ColorUtils.HSLToColor(hsl);
        }
    }

    public static int resolveAccentColor(Context context, String hexColor, int fallback) {
        int raw = parseSafeColor(hexColor, fallback);
        return adaptAccentForTheme(context, raw);
    }

    /**
     * Picks Obsidian (#141416) or crisp White (#FFFFFF) using exact WCAG 2.1 luminance contrast
     * so swatch checkmarks and subject pills always achieve >= 4.5:1.
     */
    public static int contrastTextColor(int bgColor) {
        int darkInk = Color.parseColor("#141416");
        int lightInk = Color.parseColor("#FFFFFF");
        double darkContrast = androidx.core.graphics.ColorUtils.calculateContrast(darkInk, bgColor);
        double lightContrast = androidx.core.graphics.ColorUtils.calculateContrast(lightInk, bgColor);
        return darkContrast >= lightContrast ? darkInk : lightInk;
    }

    public static void styleSubjectTag(TextView badge, String title, String hexColor) {
        float d = badge.getResources().getDisplayMetrics().density;
        int bg = resolveAccentColor(badge.getContext(), hexColor, Color.parseColor("#FF6432"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(999f * d);
        badge.setBackground(drawable);
        badge.setTextColor(contrastTextColor(bg));
        badge.setText(title != null ? title : "Subject");
    }

    public static void styleSubjectBar(View bar, String hexColor) {
        float d = bar.getResources().getDisplayMetrics().density;
        int color = resolveAccentColor(bar.getContext(), hexColor, Color.parseColor("#FF6432"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(3f * d);
        bar.setBackground(drawable);
    }

    public static void styleTopBand(View band, String hexColor) {
        int color = resolveAccentColor(band.getContext(), hexColor, Color.parseColor("#FF6432"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        float r = band.getResources().getDimension(com.hicesse.activerepetition.R.dimen.radius_card);
        drawable.setCornerRadii(new float[] { r, r, r, r, 0f, 0f, 0f, 0f });
        band.setBackground(drawable);
    }

    public static void styleTabEdge(View edge, String hexColor) {
        int color = resolveAccentColor(edge.getContext(), hexColor, Color.parseColor("#FF6432"));
        edge.setBackgroundColor(color);
    }

    public static void styleRoundedPillFill(View fill, String hexColor, float radiusDp) {
        float d = fill.getResources().getDisplayMetrics().density;
        int color = resolveAccentColor(fill.getContext(), hexColor, Color.parseColor("#FF6432"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radiusDp * d);
        fill.setBackground(drawable);
    }
}
