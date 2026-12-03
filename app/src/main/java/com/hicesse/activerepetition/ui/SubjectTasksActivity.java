package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ArchivistConfigPreferences;
import com.hicesse.activerepetition.ai.StudyContextSnapshot;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Color-Accented Card Box listing all study cards inside a single Subject.
 */
public class SubjectTasksActivity extends AppCompatActivity {

    public static final String EXTRA_SUBJECT_ID = "subject_id";
    public static final String EXTRA_SUBJECT_TITLE = "subject_title";
    public static final String EXTRA_SUBJECT_DESC = "subject_desc";
    public static final String EXTRA_SUBJECT_COLOR = "subject_color";

    private FirestoreRepository repo;
    private String subjectId;
    private String subjectTitle;
    private String subjectColor;

    private TextView txtCount;
    private View scrollEmpty;
    private View layoutLoading;
    private View layoutStatusBanner;
    private ImageView imgStatusIcon;
    private TextView txtStatusTitle;
    private TextView txtStatusMessage;
    private MaterialButton btnStatusRetry;
    private RecyclerView recycler;
    private LedgerRowAdapter adapter;
    private boolean hasLoadedTasks = false;
    @Nullable
    private String syncErrorMessage = null;

    private final List<Subject> allSubjects = new ArrayList<>();
    private final List<StudyTask> tasks = new ArrayList<>();

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemePreferences.applySavedStyle(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subject_tasks);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootSubjectTasks));
        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arBg);

        subjectId = getIntent().getStringExtra(EXTRA_SUBJECT_ID);
        subjectTitle = getIntent().getStringExtra(EXTRA_SUBJECT_TITLE);
        String subjectDesc = getIntent().getStringExtra(EXTRA_SUBJECT_DESC);
        subjectColor = getIntent().getStringExtra(EXTRA_SUBJECT_COLOR);

        if (subjectId == null) {
            finish();
            return;
        }

        repo = new FirestoreRepository();

        View topBand = findViewById(R.id.viewSubjectTopBand);
        topBand.setBackgroundColor(ColorUtils.resolveAccentColor(
                this, subjectColor, ThemeColors.resolve(this, R.attr.arPrimary)));

        findViewById(R.id.btnSubjectTasksBack).setOnClickListener(v -> finish());
        TextView txtTitle = findViewById(R.id.txtSubjectTasksTitle);
        txtTitle.setText(subjectTitle != null ? subjectTitle : "Subject");

        txtCount = findViewById(R.id.txtSubjectTaskCount);
        TextView desc = findViewById(R.id.txtSubjectHeaderDesc);
        scrollEmpty = findViewById(R.id.scrollTasksEmpty);
        layoutLoading = findViewById(R.id.layoutSubjectTasksLoading);
        layoutStatusBanner = findViewById(R.id.layoutSubjectTasksStatusBanner);
        imgStatusIcon = findViewById(R.id.imgSubjectTasksStatusIcon);
        txtStatusTitle = findViewById(R.id.txtSubjectTasksStatusTitle);
        txtStatusMessage = findViewById(R.id.txtSubjectTasksStatusMessage);
        btnStatusRetry = findViewById(R.id.btnSubjectTasksStatusRetry);

        if (subjectDesc != null && !subjectDesc.trim().isEmpty()) {
            desc.setVisibility(View.VISIBLE);
            desc.setText(subjectDesc);
        }

        recycler = findViewById(R.id.recyclerSubjectTasks);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new LedgerRowAdapter(new LedgerRowAdapter.TaskActionListener() {
            @Override
            public void onEditTask(StudyTask task) {
                List<Subject> list = !allSubjects.isEmpty() ? allSubjects : buildFallbackSubjectList();
                TaskDialogHelper.showTaskDialog(SubjectTasksActivity.this, repo, list, subjectId, task, task.getNextReview());
            }

            @Override
            public void onDeleteTask(StudyTask task) {
                confirmDeleteTask(task);
            }
        });
        recycler.setAdapter(adapter);

        View.OnClickListener openAddCard = v -> {
            List<Subject> list = !allSubjects.isEmpty() ? allSubjects : buildFallbackSubjectList();
            TaskDialogHelper.showTaskDialog(this, repo, list, subjectId, null, DateUtils.todayStr());
        };
        findViewById(R.id.btnAddSubjectTask).setOnClickListener(openAddCard);
        findViewById(R.id.btnEmptyAddFirstCard).setOnClickListener(openAddCard);

        View btnSubjectTasksCard00 = findViewById(R.id.btnSubjectTasksCard00);
        if (btnSubjectTasksCard00 != null) {
            btnSubjectTasksCard00.setClipToOutline(true);
            btnSubjectTasksCard00.setVisibility(
                    ArchivistConfigPreferences.isAiEnabled(this) ? View.VISIBLE : View.GONE);
            btnSubjectTasksCard00.setOnClickListener(v -> {
                List<Subject> subjectList = !allSubjects.isEmpty() ? allSubjects : buildFallbackSubjectList();
                StudyContextSnapshot snapshot = StudyContextSnapshot.fromAppData(
                        "subject_tasks",
                        subjectId,
                        subjectTitle,
                        subjectList,
                        tasks,
                        null
                );
                int[] loc = new int[2];
                v.getLocationOnScreen(loc);
                int cx = loc[0] + (v.getWidth() / 2);
                int cy = loc[1] + (v.getHeight() / 2);
                startActivity(ArchivistChatActivity.createIntent(this, snapshot, cx, cy));
                overridePendingTransition(0, 0);
            });
        }

        btnStatusRetry.setOnClickListener(v -> {
            if (isDeviceOffline(this)) {
                TaskDialogHelper.showStyledFeedback(
                        this, "Still offline. Check your connection and try again.");
                renderState();
                return;
            }
            syncErrorMessage = null;
            hasLoadedTasks = false;
            attachListeners();
            renderState();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        attachListeners();
        renderState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderState();
    }

    @Override
    protected void onStop() {
        super.onStop();
        detachListeners();
    }

    private void detachListeners() {
        if (subjectsReg != null) { subjectsReg.remove(); subjectsReg = null; }
        if (tasksReg != null) { tasksReg.remove(); tasksReg = null; }
    }

    private void attachListeners() {
        detachListeners();

        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                allSubjects.clear();
                allSubjects.addAll(items);
            }

            @Override
            public void onError(String errorMessage) {
                // Non-fatal
            }
        });

        tasksReg = repo.listenTasksForSubject(subjectId, new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                hasLoadedTasks = true;
                syncErrorMessage = null;
                tasks.clear();
                tasks.addAll(items);
                renderState();
            }

            @Override
            public void onError(String errorMessage) {
                hasLoadedTasks = true;
                syncErrorMessage = errorMessage;
                renderState();
            }
        });
    }

    private List<Subject> buildFallbackSubjectList() {
        List<Subject> fallback = new ArrayList<>();
        fallback.add(new Subject(subjectId, subjectTitle, null, subjectColor, 0L));
        return fallback;
    }

    private void showStatusBanner(boolean isError, String title, String message, String buttonLabel) {
        layoutStatusBanner.setVisibility(View.VISIBLE);
        layoutStatusBanner.setBackgroundResource(
                isError ? R.drawable.bg_error_banner : R.drawable.bg_soft_container);
        int accentTint = ThemeColors.resolve(
                this, isError ? R.attr.arError : R.attr.arPrimaryText);
        ImageViewCompat.setImageTintList(imgStatusIcon, ColorStateList.valueOf(accentTint));
        txtStatusTitle.setText(title);
        txtStatusTitle.setTextColor(ThemeColors.resolve(
                this, isError ? R.attr.arError : R.attr.arTextPrimary));
        txtStatusMessage.setText(message);
        btnStatusRetry.setText(buttonLabel);
    }

    private void renderState() {
        boolean offline = isDeviceOffline(this);
        boolean hasTasks = !tasks.isEmpty();

        // 1. Offline with zero cached cards
        if (offline && !hasTasks) {
            txtCount.setText("Offline");
            layoutLoading.setVisibility(View.GONE);
            scrollEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.GONE);
            showStatusBanner(
                    false,
                    "You're offline",
                    "Reconnect to load cards in this subject.",
                    "Try again");
            return;
        }

        // 2. Initial loading (online, waiting for first Firestore snapshot)
        if (!hasLoadedTasks && !hasTasks && syncErrorMessage == null) {
            txtCount.setText("Loading…");
            layoutLoading.setVisibility(View.VISIBLE);
            layoutStatusBanner.setVisibility(View.GONE);
            scrollEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.GONE);
            return;
        }

        layoutLoading.setVisibility(View.GONE);

        // 3. Firestore error state
        if (syncErrorMessage != null) {
            showStatusBanner(
                    true,
                    "Couldn't load cards",
                    friendlySyncError(syncErrorMessage, offline),
                    "Try again");
            if (!hasTasks) {
                txtCount.setText("Sync paused");
                scrollEmpty.setVisibility(View.GONE);
                recycler.setVisibility(View.GONE);
                return;
            }
        } else if (offline) {
            showStatusBanner(
                    false,
                    "You're offline",
                    "Showing saved cards. Changes will sync when you reconnect.",
                    "Retry");
        } else {
            layoutStatusBanner.setVisibility(View.GONE);
        }

        // 4. Loaded empty vs populated list
        txtCount.setText(tasks.size() + (tasks.size() == 1 ? " card" : " cards"));
        if (tasks.isEmpty()) {
            scrollEmpty.setVisibility(View.VISIBLE);
            recycler.setVisibility(View.GONE);
            adapter.submitList(new ArrayList<>());
            return;
        }

        scrollEmpty.setVisibility(View.GONE);
        recycler.setVisibility(View.VISIBLE);

        String today = DateUtils.todayStr();
        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (StudyTask task : tasks) {
            String next = task.getNextReview() != null ? task.getNextReview() : "";
            String statusLabel;
            int statusColor;
            String meta;
            if (next.compareTo(today) < 0) {
                statusLabel = "OVERDUE";
                statusColor = R.attr.arAccent;
                meta = HumanCopyFormatter.formatOverdueMeta(task, today) + " · " + HumanCopyFormatter.formatTaskMeta(task);
            } else if (next.equals(today)) {
                statusLabel = "DUE TODAY";
                statusColor = R.attr.arPrimaryText;
                meta = HumanCopyFormatter.formatTaskMeta(task);
            } else {
                statusLabel = HumanCopyFormatter.formatShortDate(next, today).toUpperCase(Locale.US);
                statusColor = R.attr.arTextMuted;
                meta = HumanCopyFormatter.formatTaskMeta(task);
            }
            rows.add(new LedgerRowAdapter.RowItem(
                    subjectTitle != null ? subjectTitle : "SUBJECT",
                    subjectColor,
                    statusLabel,
                    statusColor,
                    task.getTitle(),
                    task.getNotes(),
                    meta,
                    task
            ));
        }
        adapter.submitList(rows);
    }

    private void confirmDeleteTask(StudyTask task) {
        new AlertDialog.Builder(this)
                .setTitle("Delete card")
                .setMessage("Delete \"" + task.getTitle() + "\"?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        repo.deleteTask(task.getId(), new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                TaskDialogHelper.showStyledFeedback(SubjectTasksActivity.this, "Card deleted");
                            }

                            @Override
                            public void onError(String errorMessage) {
                                TaskDialogHelper.showStyledFeedback(
                                        SubjectTasksActivity.this,
                                        friendlySyncError(errorMessage, isDeviceOffline(SubjectTasksActivity.this)));
                            }
                        }))
                .show();
    }

    private static boolean isDeviceOffline(@Nullable Context context) {
        if (context == null) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                if (active == null) return true;
                NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                return caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }
        } catch (SecurityException ignored) {
            // Fall back to airplane mode check if ACCESS_NETWORK_STATE is not declared yet
        } catch (Exception ignored) {
            // Fall back below
        }
        try {
            return Settings.Global.getInt(
                    context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String friendlySyncError(@Nullable String rawError, boolean offline) {
        if (offline) {
            return "You're offline. Reconnect to sync your cards.";
        }
        if (rawError != null) {
            String lower = rawError.toLowerCase(Locale.US);
            if (lower.contains("not signed in") || lower.contains("unauthenticated")) {
                return "Your session expired. Sign in again to load your cards.";
            }
            if (lower.contains("permission")) {
                return "We couldn't verify access to this subject. Try again shortly.";
            }
            if (lower.contains("unavailable") || lower.contains("network")
                    || lower.contains("offline") || lower.contains("timeout")
                    || lower.contains("resolve host")) {
                return "Couldn't reach the server. Check your connection and try again.";
            }
        }
        return "Couldn't load cards right now. Check your connection and try again.";
    }
}
