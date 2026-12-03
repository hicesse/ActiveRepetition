package com.hicesse.activerepetition.ui;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.hicesse.activerepetition.R;

/**
 * Clean WindowInsets helper so screens respect system status/navigation bars,
 * light/dark system bar icons across API 24–34, and IME visibility without clipping.
 */
public final class WindowInsetsHelper {

    private WindowInsetsHelper() {}

    /**
     * Applies status bar color and synchronizes navigation bar color + light/dark bar icon contrast.
     * On API 24–25 where light navigation bar icons are unsupported, uses Deep Espresso (#1F1301)
     * in Light mode so white 3-button nav icons never disappear against warm parchment (#FDF4EA).
     */
    public static void setStatusBarColor(@Nullable Activity activity, @ColorRes int colorRes) {
        if (activity == null || activity.getWindow() == null) return;
        Window window = activity.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(ContextCompat.getColor(activity, colorRes));
        syncSystemBarAppearance(activity, window.getDecorView());
    }

    /**
     * Theme-aware overload resolving a Layer 2 semantic color attribute (e.g., {@code R.attr.arBg}).
     */
    public static void setStatusBarColorAttr(@Nullable Activity activity, @AttrRes int colorAttr) {
        if (activity == null || activity.getWindow() == null) return;
        Window window = activity.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(ThemeColors.resolve(activity, colorAttr));
        syncSystemBarAppearance(activity, window.getDecorView());
    }

    public static void applyTopBottomInsets(@NonNull View view) {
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
        requestApplyInsetsWhenAttached(view);
    }

    public static void applyTopInset(@NonNull View view) {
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
        requestApplyInsetsWhenAttached(view);
    }

    /**
     * Adds system bottom navigation bar inset (gesture pill or 3-button bar) to a floating dock's
     * bottom margin and automatically hides the dock (and optional bottom scrim) while the IME
     * keyboard is open so it never obstructs typing.
     */
    public static void applyBottomMarginInset(@NonNull View view) {
        applyBottomMarginInset(view, null);
    }

    public static void applyBottomMarginInset(@NonNull View view, @Nullable View optionalScrim) {
        if (!(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams initLp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        final int baseBottom = initLp.bottomMargin;
        final int baseLeft = initLp.leftMargin;
        final int baseRight = initLp.rightMargin;
        final int baseScrimHeight = (optionalScrim != null && optionalScrim.getLayoutParams() != null)
                ? optionalScrim.getLayoutParams().height
                : ViewGroup.LayoutParams.WRAP_CONTENT;

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            boolean imeVisible = isImeVisible(v, insets);

            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            int newLeft = baseLeft + sys.left;
            int newRight = baseRight + sys.right;
            int newBottom = baseBottom + sys.bottom;
            if (lp.leftMargin != newLeft || lp.rightMargin != newRight || lp.bottomMargin != newBottom) {
                lp.leftMargin = newLeft;
                lp.rightMargin = newRight;
                lp.bottomMargin = newBottom;
                v.setLayoutParams(lp);
            }

            if (optionalScrim != null && baseScrimHeight > 0 && optionalScrim.getLayoutParams() != null) {
                ViewGroup.LayoutParams scrimLp = optionalScrim.getLayoutParams();
                int targetHeight = baseScrimHeight + sys.bottom;
                if (scrimLp.height != targetHeight) {
                    scrimLp.height = targetHeight;
                    optionalScrim.setLayoutParams(scrimLp);
                }
            }

            // Use INVISIBLE rather than GONE so the dock always continues receiving
            // WindowInsets dispatches on API 24–29 when the keyboard closes, while still
            // ignoring touch events, TalkBack focus, and Snackbar anchor checks.
            int vis = imeVisible ? View.INVISIBLE : View.VISIBLE;
            if (v.getVisibility() != vis) {
                v.setVisibility(vis);
            }
            if (optionalScrim != null && optionalScrim.getVisibility() != vis) {
                optionalScrim.setVisibility(vis);
            }
            return insets;
        });
        requestApplyInsetsWhenAttached(view);
    }

    private static boolean isImeVisible(@NonNull View view, @NonNull WindowInsetsCompat insets) {
        if (insets.isVisible(WindowInsetsCompat.Type.ime())
                || insets.getInsets(WindowInsetsCompat.Type.ime()).bottom > 0) {
            return true;
        }
        // Fallback for API 24–29 when DecorView fitsSystemWindows=true consumes systemWindowInsets
        // before child views see them: inspect the unconsumed root WindowInsetsCompat.
        WindowInsetsCompat rootCompat = ViewCompat.getRootWindowInsets(view);
        if (rootCompat != null) {
            return rootCompat.isVisible(WindowInsetsCompat.Type.ime())
                    || rootCompat.getInsets(WindowInsetsCompat.Type.ime()).bottom > 0;
        }
        return false;
    }

    private static void syncSystemBarIconAppearance(@NonNull View view) {
        Activity activity = findActivity(view.getContext());
        if (activity == null) return;
        syncSystemBarAppearance(activity, view);
    }

    private static void syncSystemBarAppearance(@NonNull Activity activity, @NonNull View view) {
        Window window = activity.getWindow();
        if (window == null) return;
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        boolean lightBars = !ColorUtils.isNightMode(activity);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.setNavigationBarColor(ThemeColors.resolve(activity, R.attr.arBg));
        } else {
            // API 24–25 always renders white 3-button nav icons; keep dark ink nav bar in Light mode.
            int navColorAttr = lightBars ? R.attr.arTextPrimary : R.attr.arBg;
            window.setNavigationBarColor(ThemeColors.resolve(activity, navColorAttr));
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setNavigationBarContrastEnforced(false);
        }

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, view);
        if (controller != null) {
            controller.setAppearanceLightStatusBars(lightBars);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                controller.setAppearanceLightNavigationBars(lightBars);
            }
        }
    }

    private static void requestApplyInsetsWhenAttached(@NonNull View view) {
        if (ViewCompat.isAttachedToWindow(view)) {
            ViewCompat.requestApplyInsets(view);
        } else {
            view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View v) {
                    v.removeOnAttachStateChangeListener(this);
                    ViewCompat.requestApplyInsets(v);
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View v) {
                    // No-op
                }
            });
        }
    }

    @Nullable
    private static Activity findActivity(@Nullable Context context) {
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
