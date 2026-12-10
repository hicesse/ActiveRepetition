package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ArchivistBubbleCatalog;
import com.hicesse.activerepetition.ai.ArchivistBubbleEvent;
import com.hicesse.activerepetition.ai.ArchivistBubbleMessage;
import com.hicesse.activerepetition.ai.StudyContextSnapshot;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;
import com.hicesse.activerepetition.notification.ReminderPreferences;
import com.hicesse.activerepetition.ui.onboarding.OnboardingOverlayController;
import com.hicesse.activerepetition.ui.onboarding.OnboardingPreferences;
import com.hicesse.activerepetition.update.AppUpdateChecker;
import com.hicesse.activerepetition.widget.DueCardsWidgetProvider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 4-tab Card Catalog host activity with a bespoke floating capsule navigation dock.
 * Owns shared live Firestore listeners so tab switches are instant and the Review badge stays synced.
 */
public class MainActivity extends AppCompatActivity {

    public interface TabRefreshable {
        void onDataUpdated();
    }

    private FirestoreRepository repo;
    private final AppUpdateChecker appUpdateChecker = new AppUpdateChecker();

    private View tabNavHome;
    private View tabNavReview;
    private View tabNavSubjects;
    private View tabNavSettings;
    private ImageView iconNavHome;
    private ImageView iconNavReview;
    private ImageView iconNavSubjects;
    private ImageView iconNavSettings;
    private TextView labelNavHome;
    private TextView labelNavReview;
    private TextView labelNavSubjects;
    private TextView labelNavSettings;
    private TextView txtNavReviewBadge;

    private final List<Subject> subjects = new ArrayList<>();
    private final Map<String, Subject> subjectMap = new HashMap<>();
    private final List<StudyTask> allTasks = new ArrayList<>();
    private final List<String> allReviewDates = new ArrayList<>();
    private String displayName = "";

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;
    private ListenerRegistration streakReg;

    private boolean subjectsLoaded = false;
    private boolean tasksLoaded = false;
    @Nullable
    private String subjectsSyncError = null;
    @Nullable
    private String tasksSyncError = null;

    private static final String STATE_ACTIVE_NAV_ID = "state_active_nav_id";
    private static final long ONBOARDING_FALLBACK_DELAY_MS = 3000L;
    private int activeNavId = R.id.nav_home;

    private View fragmentContainerView;
    private View floatingNavDockView;
    private View containerCard00Fab;
    private ArchivistPresenceController archivistPresenceController;
    private OnboardingOverlayController onboardingController;
    private OnBackPressedCallback onboardingBackCallback;
    private final Handler onboardingFallbackHandler = new Handler(Looper.getMainLooper());
    private int prevFragmentA11y = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO;
    private int prevDockA11y = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO;
    private boolean backgroundA11ySaved = false;

    private final Runnable onboardingFallbackRunnable = () -> {
        if (isFinishing() || isDestroyed()) return;
        maybeTriggerPendingOnboarding(true);
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = new FirestoreRepository();

        if (repo.getCurrentUser() == null) {
            goToLogin();
            return;
        }

        setContentView(R.layout.activity_main);
        fragmentContainerView = findViewById(R.id.fragmentContainer);
        floatingNavDockView = findViewById(R.id.floatingNavDock);
        containerCard00Fab = findViewById(R.id.containerCard00Fab);
        View btnMainCard00Fab = findViewById(R.id.btnMainCard00Fab);
        View cardArchivistBubble = findViewById(R.id.cardArchivistBubble);
        TextView txtArchivistBubbleText = findViewById(R.id.txtArchivistBubbleText);

        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arBg);
        WindowInsetsHelper.applyTopInset(fragmentContainerView);
        WindowInsetsHelper.applyBottomMarginInset(
                floatingNavDockView,
                findViewById(R.id.viewDockBottomScrim));
        if (containerCard00Fab != null) {
            WindowInsetsHelper.applyBottomMarginInset(containerCard00Fab);
        }
        if (btnMainCard00Fab != null && cardArchivistBubble != null && txtArchivistBubbleText != null) {
            archivistPresenceController = new ArchivistPresenceController(
                    this,
                    btnMainCard00Fab,
                    cardArchivistBubble,
                    txtArchivistBubbleText,
                    new ArchivistPresenceController.Listener() {
                        @Override
                        public void onOpenChat(int revealCenterX, int revealCenterY) {
                            TactileFeedback.playTap(btnMainCard00Fab);
                            openArchivistChat(revealCenterX, revealCenterY);
                        }

                        @Override
                        public void onBubbleAction(@NonNull ArchivistBubbleMessage.TapAction action) {
                            if (action == ArchivistBubbleMessage.TapAction.OPEN_CHAT) {
                                openArchivistChat(-1, -1);
                            } else if (action == ArchivistBubbleMessage.TapAction.OPEN_OVERDUE_REVIEW) {
                                Intent i = new Intent(MainActivity.this, ReviewActivity.class);
                                i.putExtra(ReviewActivity.EXTRA_MODE, ReviewActivity.MODE_OVERDUE);
                                startActivity(i);
                            }
                        }
                    }
            );
        }

        tabNavHome = findViewById(R.id.tabNavHome);
        tabNavReview = findViewById(R.id.tabNavReview);
        tabNavSubjects = findViewById(R.id.tabNavSubjects);
        tabNavSettings = findViewById(R.id.tabNavSettings);
        iconNavHome = findViewById(R.id.iconNavHome);
        iconNavReview = findViewById(R.id.iconNavReview);
        iconNavSubjects = findViewById(R.id.iconNavSubjects);
        iconNavSettings = findViewById(R.id.iconNavSettings);
        labelNavHome = findViewById(R.id.labelNavHome);
        labelNavReview = findViewById(R.id.labelNavReview);
        labelNavSubjects = findViewById(R.id.labelNavSubjects);
        labelNavSettings = findViewById(R.id.labelNavSettings);
        txtNavReviewBadge = findViewById(R.id.txtNavReviewBadge);

        tabNavHome.setOnClickListener(v -> {
            TactileFeedback.playTap(v);
            selectNavTab(R.id.nav_home);
        });
        tabNavReview.setOnClickListener(v -> {
            TactileFeedback.playTap(v);
            selectNavTab(R.id.nav_review);
        });
        tabNavSubjects.setOnClickListener(v -> {
            TactileFeedback.playTap(v);
            selectNavTab(R.id.nav_subjects);
        });
        tabNavSettings.setOnClickListener(v -> {
            TactileFeedback.playTap(v);
            selectNavTab(R.id.nav_settings);
        });
        TactileFeedback.attachPressSpring(tabNavHome, tabNavReview, tabNavSubjects, tabNavSettings, btnMainCard00Fab);

        if (savedInstanceState != null) {
            activeNavId = savedInstanceState.getInt(STATE_ACTIVE_NAV_ID, R.id.nav_home);
            updateFloatingDockState();
        } else {
            activeNavId = R.id.nav_home;
            updateFloatingDockState();
            showFragmentForTab(R.id.nav_home);
        }

        setupOnboardingOverlay(savedInstanceState);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ACTIVE_NAV_ID, activeNavId);
        if (onboardingController != null) {
            onboardingController.saveInstanceState(outState);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (archivistPresenceController != null) {
            archivistPresenceController.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (archivistPresenceController != null) {
            archivistPresenceController.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        appUpdateChecker.dismiss();
        onboardingFallbackHandler.removeCallbacksAndMessages(null);
        if (archivistPresenceController != null) {
            archivistPresenceController.onDestroy();
        }
        if (onboardingController != null) {
            onboardingController.destroy();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (repo.getCurrentUser() == null) {
            goToLogin();
            return;
        }
        detachListeners();
        attachListeners();
        appUpdateChecker.checkForUpdates(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        detachListeners();
    }

    private void attachListeners() {
        refreshDisplayName();

        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                if (isFinishing() || isDestroyed()) return;
                subjectsLoaded = true;
                subjectsSyncError = null;
                subjects.clear();
                subjects.addAll(items);
                subjectMap.clear();
                for (Subject s : items) {
                    subjectMap.put(s.getId(), s);
                }
                notifyActiveFragment();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                subjectsLoaded = true;
                subjectsSyncError = (errorMessage != null && !errorMessage.trim().isEmpty())
                        ? errorMessage.trim()
                        : "Unable to load subjects.";
                notifyActiveFragment();
            }
        });

        tasksReg = repo.listenAllTasks(new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                if (isFinishing() || isDestroyed()) return;
                tasksLoaded = true;
                tasksSyncError = null;
                allTasks.clear();
                allTasks.addAll(items);
                ReminderPreferences.cacheTaskSchedule(MainActivity.this, items);
                updateReviewBadge();
                notifyActiveFragment();
                maybeTriggerOverdueBubble();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                tasksLoaded = true;
                tasksSyncError = (errorMessage != null && !errorMessage.trim().isEmpty())
                        ? errorMessage.trim()
                        : "Unable to load cards.";
                notifyActiveFragment();
            }
        });

        streakReg = repo.listenAllReviewDates(new FirestoreRepository.ListListener<String>() {
            @Override
            public void onUpdate(List<String> dates) {
                if (isFinishing() || isDestroyed()) return;
                allReviewDates.clear();
                allReviewDates.addAll(dates);
                notifyActiveFragment();
            }

            @Override
            public void onError(String errorMessage) {
                // Non-fatal
            }
        });
    }

    private void detachListeners() {
        if (subjectsReg != null) { subjectsReg.remove(); subjectsReg = null; }
        if (tasksReg != null) { tasksReg.remove(); tasksReg = null; }
        if (streakReg != null) { streakReg.remove(); streakReg = null; }
    }

    private void selectNavTab(int tabId) {
        if (tabId == activeNavId && getSupportFragmentManager().findFragmentById(R.id.fragmentContainer) != null) {
            return;
        }
        activeNavId = tabId;
        updateFloatingDockState();
        showFragmentForTab(tabId);
    }

    private void updateFloatingDockState() {
        int activeTint = ThemeColors.resolve(this, R.attr.arOnInk);
        int mutedTint = ThemeColors.resolve(this, R.attr.arTextMuted);

        styleNavItem(tabNavHome, iconNavHome, labelNavHome,
                activeNavId == R.id.nav_home,
                R.drawable.ic_nav_home_filled, R.drawable.ic_nav_home,
                activeTint, mutedTint);

        styleNavItem(tabNavReview, iconNavReview, labelNavReview,
                activeNavId == R.id.nav_review,
                R.drawable.ic_nav_review_filled, R.drawable.ic_nav_review,
                activeTint, mutedTint);

        styleNavItem(tabNavSubjects, iconNavSubjects, labelNavSubjects,
                activeNavId == R.id.nav_subjects,
                R.drawable.ic_nav_subjects_filled, R.drawable.ic_nav_subjects,
                activeTint, mutedTint);

        styleNavItem(tabNavSettings, iconNavSettings, labelNavSettings,
                activeNavId == R.id.nav_settings,
                R.drawable.ic_nav_settings_filled, R.drawable.ic_nav_settings,
                activeTint, mutedTint);

        updateCard00FabVisibility();
    }

    private void updateCard00FabVisibility() {
        if (archivistPresenceController == null) return;
        boolean onAllowedTab = (activeNavId == R.id.nav_home || activeNavId == R.id.nav_subjects);
        archivistPresenceController.setAllowedTab(onAllowedTab);
    }

    private void maybeTriggerOverdueBubble() {
        if (archivistPresenceController == null) return;
        if (onboardingController != null && onboardingController.isVisible()) return;
        String today = DateUtils.todayStr();
        int overdueCount = 0;
        for (StudyTask t : allTasks) {
            if (t == null) continue;
            if (t.isReviewableOn(today)
                    && t.getNextReview() != null
                    && t.getNextReview().compareTo(today) < 0) {
                overdueCount++;
            }
        }
        if (overdueCount > 0) {
            archivistPresenceController.trigger(
                    ArchivistBubbleEvent.OVERDUE_ON_LAUNCH,
                    ArchivistBubbleCatalog.Payload.forOverdue(overdueCount),
                    true
            );
        }
    }

    private void openArchivistChat(int revealCenterX, int revealCenterY) {
        String screen = activeNavId == R.id.nav_subjects ? "subjects" : "home";
        StudyContextSnapshot snapshot = StudyContextSnapshot.fromAppData(
                screen,
                null,
                null,
                subjects,
                allTasks,
                allReviewDates
        );
        startActivity(ArchivistChatActivity.createIntent(this, snapshot, revealCenterX, revealCenterY));
        if (revealCenterX >= 0 && revealCenterY >= 0) {
            overridePendingTransition(0, 0);
        }
    }

    private void styleNavItem(
            View container,
            ImageView icon,
            TextView label,
            boolean selected,
            int filledRes,
            int outlineRes,
            int activeTint,
            int mutedTint
    ) {
        container.setBackgroundResource(selected ? R.drawable.bg_dock_active_pill : 0);
        icon.setImageResource(selected ? filledRes : outlineRes);
        int tint = selected ? activeTint : mutedTint;
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(tint));
        label.setTextColor(tint);
        container.setSelected(selected);
    }

    private void showFragmentForTab(int tabId) {
        Fragment fragment;
        if (tabId == R.id.nav_review) {
            fragment = new ReviewFragment();
        } else if (tabId == R.id.nav_subjects) {
            fragment = new SubjectsFragment();
        } else if (tabId == R.id.nav_settings) {
            fragment = new SettingsFragment();
        } else {
            fragment = new HomeFragment();
        }

        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    public void switchToTab(int tabId) {
        selectNavTab(tabId);
    }

    public void refreshDisplayName() {
        repo.getUserDisplayName(new FirestoreRepository.Callback<String>() {
            @Override
            public void onSuccess(String name) {
                if (isFinishing() || isDestroyed()) return;
                displayName = name != null ? name.trim() : "";
                if (onboardingController != null) {
                    onboardingController.updateDisplayNameIfVisible(displayName);
                }
                notifyActiveFragment();
            }

            @Override
            public void onError(String errorMessage) {
                // Keep existing
            }
        });
    }

    /**
     * Returns true once both core Firestore listeners (subjects and tasks) have delivered
     * at least one snapshot (from cache or server).
     */
    public boolean isInitialSyncComplete() {
        return subjectsLoaded && tasksLoaded;
    }

    /**
     * Returns the most recent sync error from the tasks or subjects listeners, or null if healthy.
     */
    @Nullable
    public String getLastSyncError() {
        return tasksSyncError != null ? tasksSyncError : subjectsSyncError;
    }

    /**
     * Clears transient sync errors and re-attaches existing Firestore listeners without altering
     * repository logic. Immediately notifies the active fragment so loading UI can render.
     */
    public void retrySync() {
        if (repo == null || repo.getCurrentUser() == null) {
            goToLogin();
            return;
        }
        subjectsSyncError = null;
        tasksSyncError = null;
        if (!isInitialSyncComplete()) {
            subjectsLoaded = false;
            tasksLoaded = false;
        }
        detachListeners();
        attachListeners();
        notifyActiveFragment();
    }

    private void updateReviewBadge() {
        if (txtNavReviewBadge == null) return;
        String today = DateUtils.todayStr();
        int dueAndOverdue = 0;
        for (StudyTask t : allTasks) {
            if (t.isReviewableOn(today)) {
                dueAndOverdue++;
            }
        }
        if (dueAndOverdue > 0) {
            txtNavReviewBadge.setVisibility(View.VISIBLE);
            txtNavReviewBadge.setText(dueAndOverdue > 99 ? "99+" : String.valueOf(dueAndOverdue));
            tabNavReview.setContentDescription(dueAndOverdue == 1
                    ? getString(R.string.nav_review_due_one_cd)
                    : getString(R.string.nav_review_due_cd, dueAndOverdue));
        } else {
            txtNavReviewBadge.setVisibility(View.GONE);
            tabNavReview.setContentDescription(getString(R.string.nav_review_none_cd));
        }
    }

    private void notifyActiveFragment() {
        Fragment f = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
        if (f != null && f.isAdded()) {
            if (f instanceof HomeFragment) {
                ((HomeFragment) f).updateSyncState(isInitialSyncComplete(), getLastSyncError());
            } else if (f instanceof ReviewFragment) {
                ((ReviewFragment) f).updateSyncState(isInitialSyncComplete(), getLastSyncError());
            } else if (f instanceof SubjectsFragment) {
                ((SubjectsFragment) f).updateSyncState(isInitialSyncComplete(), getLastSyncError());
            } else if (f instanceof TabRefreshable) {
                ((TabRefreshable) f).onDataUpdated();
            }
        }
        if (isInitialSyncComplete() && repo != null && repo.getCurrentUser() != null) {
            DueCardsWidgetProvider.syncAndRefresh(this, allTasks, allReviewDates, DateUtils.todayStr());
        }
        maybeTriggerPendingOnboarding(false);
    }

    private void setupOnboardingOverlay(@Nullable Bundle savedInstanceState) {
        onboardingBackCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                if (onboardingController != null) {
                    onboardingController.handleBackPressed();
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, onboardingBackCallback);

        onboardingController = new OnboardingOverlayController(
                findViewById(R.id.rootMain),
                new OnboardingOverlayController.Listener() {
                    @Override
                    public void onOverlayShown() {
                        onboardingBackCallback.setEnabled(true);
                        if (archivistPresenceController != null) {
                            archivistPresenceController.setSuppressed(true);
                        }
                        if (!backgroundA11ySaved) {
                            prevFragmentA11y = fragmentContainerView.getImportantForAccessibility();
                            prevDockA11y = floatingNavDockView.getImportantForAccessibility();
                            backgroundA11ySaved = true;
                        }
                        fragmentContainerView.setImportantForAccessibility(
                                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                        floatingNavDockView.setImportantForAccessibility(
                                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                    }

                    @Override
                    public void onOverlayDismissed(boolean finishedNormally, boolean skipped, boolean isReplay) {
                        onboardingBackCallback.setEnabled(false);
                        if (archivistPresenceController != null) {
                            archivistPresenceController.setSuppressed(false);
                        }
                        if (backgroundA11ySaved) {
                            fragmentContainerView.setImportantForAccessibility(prevFragmentA11y);
                            floatingNavDockView.setImportantForAccessibility(prevDockA11y);
                            backgroundA11ySaved = false;
                        }
                        String uid = repo != null ? repo.getCurrentUid() : null;
                        OnboardingPreferences.markCompleted(MainActivity.this, uid);
                    }
                }
        );

        boolean restored = onboardingController.restoreInstanceState(
                savedInstanceState,
                resolveOnboardingDisplayName()
        );
        if (!restored && isOnboardingAutoTriggerEligible()) {
            onboardingFallbackHandler.postDelayed(onboardingFallbackRunnable, ONBOARDING_FALLBACK_DELAY_MS);
        }
    }

    private boolean isOnboardingAutoTriggerEligible() {
        String uid = repo != null ? repo.getCurrentUid() : null;
        return OnboardingPreferences.isPending(this, uid)
                && !OnboardingPreferences.isCompleted(this, uid);
    }

    private void maybeTriggerPendingOnboarding(boolean forceFallback) {
        if (onboardingController == null || onboardingController.isVisible()) return;
        if (!isOnboardingAutoTriggerEligible()) {
            onboardingFallbackHandler.removeCallbacks(onboardingFallbackRunnable);
            return;
        }
        if (forceFallback || isInitialSyncComplete()) {
            onboardingFallbackHandler.removeCallbacks(onboardingFallbackRunnable);
            onboardingController.start(resolveOnboardingDisplayName(), false);
        }
    }

    @Nullable
    private String resolveOnboardingDisplayName() {
        if (displayName != null && !displayName.trim().isEmpty()) {
            return displayName.trim();
        }
        FirebaseUser user = repo != null ? repo.getCurrentUser() : null;
        return user != null ? user.getDisplayName() : null;
    }

    public void replayOnboardingGuide() {
        if (onboardingController == null) return;
        onboardingFallbackHandler.removeCallbacks(onboardingFallbackRunnable);
        onboardingController.start(resolveOnboardingDisplayName(), true);
    }

    public FirestoreRepository getRepo() { return repo; }
    public List<Subject> getSubjects() { return subjects; }
    public Map<String, Subject> getSubjectMap() { return subjectMap; }
    public List<StudyTask> getAllTasks() { return allTasks; }
    public List<String> getAllReviewDates() { return allReviewDates; }
    public String getDisplayName() { return displayName; }

    public void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
