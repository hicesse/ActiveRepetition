package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;
import com.hicesse.activerepetition.notification.ReminderPreferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 4-tab Aura Study host activity (Home, Review, Subjects, Settings).
 * Owns the shared live Firestore listeners so tab switches are instant and the Review badge stays synced.
 */
public class MainActivity extends AppCompatActivity {

    public interface TabRefreshable {
        void onDataUpdated();
    }

    private FirestoreRepository repo;
    private BottomNavigationView bottomNav;

    private final List<Subject> subjects = new ArrayList<>();
    private final Map<String, Subject> subjectMap = new HashMap<>();
    private final List<StudyTask> allTasks = new ArrayList<>();
    private final List<String> allReviewDates = new ArrayList<>();
    private String displayName = "";

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;
    private ListenerRegistration streakReg;

    private static final String STATE_ACTIVE_NAV_ID = "state_active_nav_id";
    private int activeNavId = R.id.nav_home;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = new FirestoreRepository();

        if (repo.getCurrentUser() == null) {
            goToLogin();
            return;
        }

        setContentView(R.layout.activity_main);
        WindowInsetsHelper.applyTopInset(findViewById(R.id.rootMain));
        bottomNav = findViewById(R.id.bottomNav);

        if (savedInstanceState != null) {
            activeNavId = savedInstanceState.getInt(STATE_ACTIVE_NAV_ID, R.id.nav_home);
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == activeNavId && getSupportFragmentManager().findFragmentById(R.id.fragmentContainer) != null) {
                return true;
            }
            activeNavId = id;
            showFragmentForTab(id);
            return true;
        });

        if (savedInstanceState == null) {
            activeNavId = R.id.nav_home;
            showFragmentForTab(R.id.nav_home);
        }
    }

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ACTIVE_NAV_ID, activeNavId);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (repo.getCurrentUser() == null) {
            goToLogin();
            return;
        }

        refreshDisplayName();

        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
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
                Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });

        tasksReg = repo.listenAllTasks(new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                allTasks.clear();
                allTasks.addAll(items);
                ReminderPreferences.cacheTaskSchedule(MainActivity.this, items);
                updateReviewBadge();
                notifyActiveFragment();
            }

            @Override
            public void onError(String errorMessage) {
                Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });

        streakReg = repo.listenAllReviewDates(new FirestoreRepository.ListListener<String>() {
            @Override
            public void onUpdate(List<String> dates) {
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

    @Override
    protected void onStop() {
        super.onStop();
        if (subjectsReg != null) { subjectsReg.remove(); subjectsReg = null; }
        if (tasksReg != null) { tasksReg.remove(); tasksReg = null; }
        if (streakReg != null) { streakReg.remove(); streakReg = null; }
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
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    public void switchToTab(int tabId) {
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(tabId);
        }
    }

    public void refreshDisplayName() {
        repo.getUserDisplayName(new FirestoreRepository.Callback<String>() {
            @Override
            public void onSuccess(String name) {
                displayName = name != null ? name.trim() : "";
                notifyActiveFragment();
            }

            @Override
            public void onError(String errorMessage) {
                // Keep existing
            }
        });
    }

    private void updateReviewBadge() {
        if (bottomNav == null) return;
        String today = DateUtils.todayStr();
        int dueAndOverdue = 0;
        for (StudyTask t : allTasks) {
            if (t.isReviewableOn(today)) {
                dueAndOverdue++;
            }
        }
        BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.nav_review);
        if (dueAndOverdue > 0) {
            badge.setVisible(true);
            badge.setNumber(dueAndOverdue);
            badge.setBackgroundColor(ContextCompat.getColor(this, R.color.ar_accent));
            badge.setBadgeTextColor(ContextCompat.getColor(this, R.color.ar_on_accent));
        } else {
            badge.setVisible(false);
        }
    }

    private void notifyActiveFragment() {
        Fragment f = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
        if (f instanceof TabRefreshable && f.isAdded()) {
            ((TabRefreshable) f).onDataUpdated();
        }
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
