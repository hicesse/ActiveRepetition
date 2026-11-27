package com.hicesse.activerepetition.ui;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.View;
import android.view.Window;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Clean WindowInsets helper so screens respect system status/navigation bars and light/dark bar icons.
 */
public final class WindowInsetsHelper {

    private WindowInsetsHelper() {}

    public static void setStatusBarColor(Activity activity, int colorRes) {
        if (activity == null || activity.getWindow() == null) return;
        activity.getWindow().setStatusBarColor(
                androidx.core.content.ContextCompat.getColor(activity, colorRes));
    }

    public static void applyTopBottomInsets(View view) {
        syncSystemBarIconAppearance(view);
        final int baseLeft = view.getPaddingLeft();
        final int baseTop = view.getPaddingTop();
        final int baseRight = view.getPaddingRight();
        final int baseBottom = view.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(baseLeft + sys.left, baseTop + sys.top, baseRight + sys.right, baseBottom + sys.bottom);
            return insets;
        });
    }

    public static void applyTopInset(View view) {
        syncSystemBarIconAppearance(view);
        final int baseLeft = view.getPaddingLeft();
        final int baseTop = view.getPaddingTop();
        final int baseRight = view.getPaddingRight();
        final int baseBottom = view.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(baseLeft + sys.left, baseTop + sys.top, baseRight + sys.right, baseBottom);
            return insets;
        });
    }

    /**
     * Adds system bottom navigation bar inset (gesture pill or 3-button bar) to a floating dock's
     * bottom margin and automatically hides the dock (and optional bottom scrim) while the IME
     * keyboard is open so it never obstructs typing.
     */
    public static void applyBottomMarginInset(View view) {
        applyBottomMarginInset(view, null);
    }

    public static void applyBottomMarginInset(View view, View optionalScrim) {
        if (!(view.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)) return;
        android.view.ViewGroup.MarginLayoutParams initLp =
                (android.view.ViewGroup.MarginLayoutParams) view.getLayoutParams();
        final int baseBottom = initLp.bottomMargin;
        final int baseLeft = initLp.leftMargin;
        final int baseRight = initLp.rightMargin;

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            boolean imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());

            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
            lp.leftMargin = baseLeft + sys.left;
            lp.rightMargin = baseRight + sys.right;
            lp.bottomMargin = baseBottom + sys.bottom;
            v.setLayoutParams(lp);

            int vis = imeVisible ? View.GONE : View.VISIBLE;
            v.setVisibility(vis);
            if (optionalScrim != null) {
                optionalScrim.setVisibility(vis);
            }
            return insets;
        });
    }

    private static void syncSystemBarIconAppearance(View view) {
        Activity activity = findActivity(view.getContext());
        if (activity == null) return;
        Window window = activity.getWindow();
        if (window == null) return;
        boolean lightBars = !ColorUtils.isNightMode(activity);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, view);
        if (controller != null) {
            controller.setAppearanceLightStatusBars(lightBars);
            controller.setAppearanceLightNavigationBars(lightBars);
        }
    }

    private static Activity findActivity(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }
}
