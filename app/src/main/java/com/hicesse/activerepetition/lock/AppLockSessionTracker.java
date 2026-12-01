package com.hicesse.activerepetition.lock;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.hicesse.activerepetition.ui.AppLockActivity;
import com.hicesse.activerepetition.ui.LoginActivity;

/**
 * Tracks app foreground/background transitions so Study Lock protects authenticated screens
 * on cold launch and after returning from background beyond the configured timeout.
 */
public final class AppLockSessionTracker implements Application.ActivityLifecycleCallbacks {

    private static volatile AppLockSessionTracker instance;

    private final Application app;
    private int startedActivities = 0;
    private boolean isChangingConfig = false;
    private boolean sessionUnlocked = false;
    private long lastBackgroundedAtMs = 0L;
    private boolean lockScreenVisible = false;
    private boolean suppressNextBackground = false;

    private AppLockSessionTracker(@NonNull Application app) {
        this.app = app;
    }

    public static void install(@NonNull Application app) {
        if (instance == null) {
            AppLockSessionTracker tracker = new AppLockSessionTracker(app);
            instance = tracker;
            app.registerActivityLifecycleCallbacks(tracker);
        }
    }

    public static void markSessionUnlocked() {
        AppLockSessionTracker tracker = instance;
        if (tracker != null) {
            tracker.sessionUnlocked = true;
            tracker.lastBackgroundedAtMs = 0L;
        }
    }

    public static void resetSession() {
        AppLockSessionTracker tracker = instance;
        if (tracker != null) {
            tracker.sessionUnlocked = false;
            tracker.lastBackgroundedAtMs = 0L;
            tracker.suppressNextBackground = false;
        }
    }

    /**
     * Prevents a single transient system flow (such as Google Credential Manager re-auth)
     * from triggering the lock screen upon return.
     */
    public static void suppressNextBackgroundLock() {
        AppLockSessionTracker tracker = instance;
        if (tracker != null) {
            tracker.suppressNextBackground = true;
        }
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {}

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        boolean returningFromBackground = (startedActivities == 0 && !isChangingConfig);
        startedActivities++;

        if (activity instanceof AppLockActivity) {
            lockScreenVisible = true;
            return;
        }
        if (activity instanceof LoginActivity) {
            return;
        }

        if (returningFromBackground && suppressNextBackground) {
            suppressNextBackground = false;
            lastBackgroundedAtMs = 0L;
            return;
        }

        maybeLaunchLockScreen(activity);
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {}

    @Override
    public void onActivityPaused(@NonNull Activity activity) {}

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        isChangingConfig = activity.isChangingConfigurations();
        if (activity instanceof AppLockActivity) {
            lockScreenVisible = false;
        }
        startedActivities = Math.max(0, startedActivities - 1);
        if (startedActivities == 0 && !isChangingConfig) {
            lastBackgroundedAtMs = System.currentTimeMillis();
        }
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        if (activity instanceof AppLockActivity) {
            lockScreenVisible = false;
        }
    }

    private void maybeLaunchLockScreen(@NonNull Activity activity) {
        if (lockScreenVisible || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        String uid = user.getUid();
        boolean enabled = StudyLockPreferences.isEnabled(app, uid);
        int timeoutMinutes = StudyLockPreferences.getTimeoutMinutes(app, uid);
        long nowMs = System.currentTimeMillis();

        if (StudyLockPolicy.shouldRequireUnlock(
                enabled, sessionUnlocked, lastBackgroundedAtMs, nowMs, timeoutMinutes)) {
            sessionUnlocked = false;
            lockScreenVisible = true;
            Intent intent = new Intent(activity, AppLockActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else {
            lastBackgroundedAtMs = 0L;
        }
    }
}
