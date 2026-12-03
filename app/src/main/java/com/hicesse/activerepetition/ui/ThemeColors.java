package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.util.TypedValue;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

/**
 * Resolves Layer 2 semantic theme color attributes (?attr/ar*) against the active Activity theme.
 * Using this instead of {@code ContextCompat.getColor(ctx, R.color.*)} ensures Java views and custom
 * canvas drawings automatically adapt whenever a new color theme (e.g., Peach, Sage) is active.
 */
public final class ThemeColors {

    private ThemeColors() {}

    @ColorInt
    public static int resolve(@NonNull Context context, @AttrRes int attrRes) {
        return resolve(context, attrRes, Color.TRANSPARENT);
    }

    @ColorInt
    public static int resolve(@NonNull Context context, @AttrRes int attrRes, @ColorInt int fallback) {
        TypedValue tv = new TypedValue();
        if (!context.getTheme().resolveAttribute(attrRes, tv, true)) {
            return fallback;
        }
        if (tv.resourceId != 0) {
            return ContextCompat.getColor(context, tv.resourceId);
        }
        return tv.data;
    }

    @NonNull
    public static ColorStateList resolveStateList(@NonNull Context context, @AttrRes int attrRes) {
        return ColorStateList.valueOf(resolve(context, attrRes));
    }
}
