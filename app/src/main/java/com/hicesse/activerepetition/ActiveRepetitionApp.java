package com.hicesse.activerepetition;

import android.app.Application;

import com.hicesse.activerepetition.lock.AppLockSessionTracker;
import com.hicesse.activerepetition.ui.ThemePreferences;

/**
 * Application entry point that applies the saved Appearance mode before any Activity draws
 * and installs the Study Lock session lifecycle tracker.
 */
public class ActiveRepetitionApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        ThemePreferences.applySavedTheme(this);
        com.hicesse.activerepetition.ui.TactileFeedback.init(this);
        AppLockSessionTracker.install(this);
    }
}
