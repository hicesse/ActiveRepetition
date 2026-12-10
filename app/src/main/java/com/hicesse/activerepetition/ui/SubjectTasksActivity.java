package com.hicesse.activerepetition.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ArchivistConfigPreferences;
import com.hicesse.activerepetition.ai.StudyContextSnapshot;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.CardFilterEngine;
import com.hicesse.activerepetition.domain.CardFilterEngine.FilterMode;
import com.hicesse.activerepetition.domain.CsvCardCodec;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.lock.AppLockSessionTracker;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Color-Accented Card Box listing all study cards inside a single Subject.
 */
public class SubjectTasksActivity extends AppCompatActivity {

    public static final String EXTRA_SUBJECT_ID = "subject_id";
    public static final String EXTRA_SUBJECT_TITLE = "subject_title";
    public static final String EXTRA_SUBJECT_DESC = "subject_desc";
    public static final String EXTRA_SUBJECT_COLOR = "subject_color";

    private static final String STATE_SEARCH_QUERY = "state_search_query";
    private static final String STATE_FILTER_MODE = "state_filter_mode";
    private static final String STATE_SELECTION_MODE = "state_selection_mode";
    private static final String STATE_SELECTED_IDS = "state_selected_ids";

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
    private View layoutBulkActionBar;
    private TextView txtBulkCount;
    private MaterialButton btnBulkSelectAll;
    private MaterialButton btnBulkMove;
    private MaterialButton btnBulkDelete;
    private View layoutSearchFilterControls;
    private TextInputEditText edtSearch;
    private ChipGroup chipGroupFilters;
    private Chip chipAll;
    private Chip chipDue;
    private Chip chipOverdue;
    private Chip chipNew;
    private Chip chipStarred;
    private View layoutFilterNoMatches;
    private RecyclerView recycler;
    private LedgerRowAdapter adapter;
    private boolean hasLoadedTasks = false;
    @Nullable
    private String syncErrorMessage = null;

    private String searchQuery = "";
    private FilterMode activeFilterMode = FilterMode.ALL;
    private boolean selectionMode = false;
    private final Set<String> selectedTaskIds = new HashSet<>();

    private final List<Subject> allSubjects = new ArrayList<>();
    private final List<StudyTask> tasks = new ArrayList<>();
    private final List<StudyTask> visibleTasks = new ArrayList<>();

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;

    private final ActivityResultLauncher<Intent> exportCsvLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
                    return;
                }
                Uri uri = result.getData().getData();
                if (uri == null) return;
                List<Subject> subjectList = !allSubjects.isEmpty() ? allSubjects : buildFallbackSubjectList();
                CsvTransferHelper.exportToUriAsync(
                        this,
                        uri,
                        tasks,
                        subjectList,
                        new FirestoreRepository.Callback<Integer>() {
                            @Override
                            public void onSuccess(Integer count) {
                                if (isFinishing() || isDestroyed()) return;
                                int n = count != null ? count : 0;
                                String msg = n == 1
                                        ? getString(R.string.csv_exported_one_feedback)
                                        : getString(R.string.csv_exported_feedback, n);
                                TaskDialogHelper.showStyledFeedback(SubjectTasksActivity.this, msg);
                            }

                            @Override
                            public void onError(String errorMessage) {
                                if (isFinishing() || isDestroyed()) return;
                                TaskDialogHelper.showStyledFeedback(
                                        SubjectTasksActivity.this,
                                        getString(R.string.csv_export_failed, errorMessage)
                                );
                            }
                        }
                );
            });

    private final ActivityResultLauncher<Intent> importCsvLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
                    return;
                }
                Uri uri = result.getData().getData();
                if (uri == null) return;
                CsvTransferHelper.readAndParseImportUriAsync(
                        this,
                        uri,
                        subjectTitle,
                        new FirestoreRepository.Callback<CsvCardCodec.ParseResult>() {
                            @Override
                            public void onSuccess(CsvCardCodec.ParseResult parseResult) {
                                if (isFinishing() || isDestroyed()) return;
                                List<Subject> subjectList = !allSubjects.isEmpty()
                                        ? allSubjects : buildFallbackSubjectList();
                                CsvTransferHelper.showImportPreviewDialog(
                                        SubjectTasksActivity.this,
                                        parseResult,
                                        subjectList,
                                        subjectTitle,
                                        () -> commitSubjectCsvImport(parseResult, subjectList)
                                );
                            }

                            @Override
                            public void onError(String errorMessage) {
                                if (isFinishing() || isDestroyed()) return;
                                TaskDialogHelper.showStyledFeedback(
                                        SubjectTasksActivity.this,
                                        getString(R.string.csv_import_failed, errorMessage)
                                );
                            }
                        }
                );
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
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
        txtTitle.setText(subjectTitle != null ? subjectTitle : getString(R.string.subject_cards_default_title));

        txtCount = findViewById(R.id.txtSubjectTaskCount);
        TextView desc = findViewById(R.id.txtSubjectHeaderDesc);
        scrollEmpty = findViewById(R.id.scrollTasksEmpty);
        layoutLoading = findViewById(R.id.layoutSubjectTasksLoading);
        layoutStatusBanner = findViewById(R.id.layoutSubjectTasksStatusBanner);
        imgStatusIcon = findViewById(R.id.imgSubjectTasksStatusIcon);
        txtStatusTitle = findViewById(R.id.txtSubjectTasksStatusTitle);
        txtStatusMessage = findViewById(R.id.txtSubjectTasksStatusMessage);
        btnStatusRetry = findViewById(R.id.btnSubjectTasksStatusRetry);
        layoutBulkActionBar = findViewById(R.id.layoutBulkActionBar);
        txtBulkCount = findViewById(R.id.txtBulkCount);
        btnBulkSelectAll = findViewById(R.id.btnBulkSelectAll);
        btnBulkMove = findViewById(R.id.btnBulkMove);
        btnBulkDelete = findViewById(R.id.btnBulkDelete);
        layoutSearchFilterControls = findViewById(R.id.layoutSearchFilterControls);
        edtSearch = findViewById(R.id.edtSubjectSearch);
        chipGroupFilters = findViewById(R.id.chipGroupCardFilters);
        chipAll = findViewById(R.id.chipFilterAll);
        chipDue = findViewById(R.id.chipFilterDue);
        chipOverdue = findViewById(R.id.chipFilterOverdue);
        chipNew = findViewById(R.id.chipFilterNew);
        chipStarred = findViewById(R.id.chipFilterStarred);
        layoutFilterNoMatches = findViewById(R.id.layoutFilterNoMatches);

        if (savedInstanceState != null) {
            searchQuery = savedInstanceState.getString(STATE_SEARCH_QUERY, "");
            String savedMode = savedInstanceState.getString(STATE_FILTER_MODE);
            if (savedMode != null) {
                try {
                    activeFilterMode = FilterMode.valueOf(savedMode);
                } catch (IllegalArgumentException ignored) {
                    activeFilterMode = FilterMode.ALL;
                }
            }
            selectionMode = savedInstanceState.getBoolean(STATE_SELECTION_MODE, false);
            ArrayList<String> savedIds = savedInstanceState.getStringArrayList(STATE_SELECTED_IDS);
            if (savedIds != null) {
                selectedTaskIds.addAll(savedIds);
            }
        }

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
        adapter.setSelectionListener(new LedgerRowAdapter.SelectionListener() {
            @Override
            public void onStartSelection(@NonNull StudyTask task) {
                if (task.getId() == null) return;
                selectionMode = true;
                selectedTaskIds.add(task.getId());
                updateSelectionUi();
            }

            @Override
            public void onToggleSelection(@NonNull StudyTask task) {
                if (task.getId() == null) return;
                if (selectedTaskIds.contains(task.getId())) {
                    selectedTaskIds.remove(task.getId());
                    if (selectedTaskIds.isEmpty()) {
                        selectionMode = false;
                    }
                } else {
                    selectedTaskIds.add(task.getId());
                }
                updateSelectionUi();
            }
        });
        recycler.setAdapter(adapter);

        setupSearchAndFilterControls();
        setupBulkActionBar();
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (selectionMode) {
                    exitSelectionMode();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        View.OnClickListener openAddCard = v -> {
            List<Subject> list = !allSubjects.isEmpty() ? allSubjects : buildFallbackSubjectList();
            TaskDialogHelper.showTaskDialog(this, repo, list, subjectId, null, DateUtils.todayStr());
        };
        findViewById(R.id.btnAddSubjectTask).setOnClickListener(openAddCard);
        findViewById(R.id.btnEmptyAddFirstCard).setOnClickListener(openAddCard);
        View btnSubjectMenu = findViewById(R.id.btnSubjectTasksMenu);
        if (btnSubjectMenu != null) {
            btnSubjectMenu.setOnClickListener(this::showSubjectOptionsMenu);
        }

        View btnSubjectTasksCard00 = findViewById(R.id.btnSubjectTasksCard00);
        if (btnSubjectTasksCard00 != null) {
            btnSubjectTasksCard00.setClipToOutline(true);
            btnSubjectTasksCard00.setVisibility(
                    ArchivistConfigPreferences.isAiEnabled(this) ? View.VISIBLE : View.GONE);
            btnSubjectTasksCard00.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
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
                        this, getString(R.string.sync_still_offline_feedback));
                renderState();
                return;
            }
            syncErrorMessage = null;
            hasLoadedTasks = false;
            attachListeners();
            renderState();
        });
    }

    private void showSubjectOptionsMenu(@NonNull View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, R.string.csv_menu_export_subject);
        popup.getMenu().add(0, 2, 1, R.string.csv_menu_import_into_subject);
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                if (tasks.isEmpty()) {
                    TaskDialogHelper.showStyledFeedback(this, getString(R.string.csv_export_empty));
                    return true;
                }
                AppLockSessionTracker.suppressNextBackgroundLock();
                exportCsvLauncher.launch(CsvTransferHelper.createExportIntent(subjectTitle));
                return true;
            }
            if (item.getItemId() == 2) {
                AppLockSessionTracker.suppressNextBackgroundLock();
                importCsvLauncher.launch(CsvTransferHelper.createImportIntent());
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void commitSubjectCsvImport(
            @NonNull CsvCardCodec.ParseResult parseResult,
            @NonNull List<Subject> subjectList
    ) {
        repo.importCsvCardsBatch(
                parseResult.validCards,
                subjectList,
                subjectId,
                new FirestoreRepository.Callback<FirestoreRepository.CsvImportSummary>() {
                    @Override
                    public void onSuccess(FirestoreRepository.CsvImportSummary summary) {
                        if (isFinishing() || isDestroyed() || summary == null) return;
                        TaskDialogHelper.showStyledFeedback(
                                SubjectTasksActivity.this,
                                getString(R.string.csv_imported_feedback, summary.importedCards)
                        );
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isFinishing() || isDestroyed()) return;
                        TaskDialogHelper.showStyledFeedback(
                                SubjectTasksActivity.this,
                                getString(R.string.csv_import_failed, errorMessage)
                        );
                    }
                }
        );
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
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_SEARCH_QUERY, searchQuery);
        outState.putString(STATE_FILTER_MODE, activeFilterMode.name());
        outState.putBoolean(STATE_SELECTION_MODE, selectionMode);
        outState.putStringArrayList(STATE_SELECTED_IDS, new ArrayList<>(selectedTaskIds));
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
            txtCount.setText(R.string.subject_tasks_offline_count);
            layoutLoading.setVisibility(View.GONE);
            layoutSearchFilterControls.setVisibility(View.GONE);
            layoutFilterNoMatches.setVisibility(View.GONE);
            scrollEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.GONE);
            showStatusBanner(
                    false,
                    getString(R.string.stats_offline_title),
                    getString(R.string.subject_cards_offline_body),
                    getString(R.string.common_try_again));
            updateSelectionUi();
            return;
        }

        // 2. Initial loading (online, waiting for first Firestore snapshot)
        if (!hasLoadedTasks && !hasTasks && syncErrorMessage == null) {
            txtCount.setText(R.string.common_loading);
            layoutLoading.setVisibility(View.VISIBLE);
            layoutSearchFilterControls.setVisibility(View.GONE);
            layoutFilterNoMatches.setVisibility(View.GONE);
            layoutStatusBanner.setVisibility(View.GONE);
            scrollEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.GONE);
            updateSelectionUi();
            return;
        }

        layoutLoading.setVisibility(View.GONE);

        // 3. Firestore error state
        if (syncErrorMessage != null) {
            showStatusBanner(
                    true,
                    getString(R.string.subject_tasks_sync_error_title),
                    friendlySyncError(syncErrorMessage, offline),
                    getString(R.string.common_try_again));
            if (!hasTasks) {
                txtCount.setText(R.string.subject_tasks_sync_paused_count);
                layoutSearchFilterControls.setVisibility(View.GONE);
                layoutFilterNoMatches.setVisibility(View.GONE);
                scrollEmpty.setVisibility(View.GONE);
                recycler.setVisibility(View.GONE);
                updateSelectionUi();
                return;
            }
        } else if (offline) {
            showStatusBanner(
                    false,
                    getString(R.string.stats_offline_title),
                    getString(R.string.home_offline_cached_body),
                    getString(R.string.common_retry));
        } else {
            layoutStatusBanner.setVisibility(View.GONE);
        }

        // 4. Loaded empty vs populated list
        txtCount.setText(tasks.size() == 1
                ? getString(R.string.stats_subject_one_card)
                : getString(R.string.stats_subject_cards_count, tasks.size()));
        if (tasks.isEmpty()) {
            visibleTasks.clear();
            selectionMode = false;
            selectedTaskIds.clear();
            layoutSearchFilterControls.setVisibility(View.GONE);
            layoutFilterNoMatches.setVisibility(View.GONE);
            scrollEmpty.setVisibility(View.VISIBLE);
            recycler.setVisibility(View.GONE);
            adapter.submitList(new ArrayList<>());
            updateSelectionUi();
            return;
        }

        scrollEmpty.setVisibility(View.GONE);
        layoutSearchFilterControls.setVisibility(View.VISIBLE);

        String today = DateUtils.todayStr();
        updateFilterChipCounts(today);
        pruneMissingSelections();

        List<StudyTask> filtered = CardFilterEngine.filter(tasks, activeFilterMode, searchQuery, today);
        visibleTasks.clear();
        visibleTasks.addAll(filtered);

        if (filtered.isEmpty()) {
            layoutFilterNoMatches.setVisibility(View.VISIBLE);
            recycler.setVisibility(View.GONE);
            adapter.submitList(new ArrayList<>());
            updateSelectionUi();
            return;
        }

        layoutFilterNoMatches.setVisibility(View.GONE);
        recycler.setVisibility(View.VISIBLE);

        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (StudyTask task : filtered) {
            String next = task.getNextReview() != null ? task.getNextReview() : "";
            String statusLabel;
            int statusColor;
            String meta;
            if (next.compareTo(today) < 0) {
                statusLabel = getString(R.string.card_status_overdue);
                statusColor = R.attr.arAccent;
                meta = HumanCopyFormatter.formatOverdueMeta(this, task, today)
                        + " · " + HumanCopyFormatter.formatTaskMeta(this, task);
            } else if (next.equals(today)) {
                statusLabel = getString(R.string.card_status_due_today);
                statusColor = R.attr.arPrimaryText;
                meta = HumanCopyFormatter.formatTaskMeta(this, task);
            } else {
                statusLabel = HumanCopyFormatter.formatShortDate(this, next, today)
                        .toUpperCase(HumanCopyFormatter.activeDisplayLocale(this));
                statusColor = R.attr.arTextMuted;
                meta = HumanCopyFormatter.formatTaskMeta(this, task);
            }
            rows.add(new LedgerRowAdapter.RowItem(
                    subjectTitle != null ? subjectTitle : getString(R.string.sheet_card_subject_label),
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
        updateSelectionUi();
    }

    private void setupSearchAndFilterControls() {
        if (!searchQuery.isEmpty()) {
            edtSearch.setText(searchQuery);
        }
        chipGroupFilters.check(chipIdForMode(activeFilterMode));

        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String next = s != null ? s.toString() : "";
                if (!next.equals(searchQuery)) {
                    searchQuery = next;
                    renderState();
                }
            }
        });

        chipGroupFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            FilterMode next = modeForChipId(checkedIds.get(0));
            if (next != activeFilterMode) {
                TactileFeedback.playTap(group);
                activeFilterMode = next;
                renderState();
            }
        });

        View btnResetFilters = findViewById(R.id.btnResetFilters);
        TactileFeedback.attachPressSpring(
                chipAll, chipDue, chipOverdue, chipNew, chipStarred,
                btnBulkSelectAll, btnBulkMove, btnBulkDelete, btnResetFilters,
                findViewById(R.id.btnSubjectTasksCard00),
                findViewById(R.id.btnEmptyAddFirstCard));
        if (btnResetFilters != null) {
            btnResetFilters.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
                searchQuery = "";
                activeFilterMode = FilterMode.ALL;
                edtSearch.setText("");
                chipGroupFilters.check(R.id.chipFilterAll);
                renderState();
            });
        }
    }

    private void setupBulkActionBar() {
        findViewById(R.id.btnBulkClose).setOnClickListener(v -> exitSelectionMode());
        btnBulkSelectAll.setOnClickListener(v -> {
            if (visibleTasks.isEmpty()) return;
            boolean allVisibleSelected = true;
            for (StudyTask t : visibleTasks) {
                if (t.getId() != null && !selectedTaskIds.contains(t.getId())) {
                    allVisibleSelected = false;
                    break;
                }
            }
            if (allVisibleSelected) {
                selectedTaskIds.clear();
                selectionMode = false;
            } else {
                selectionMode = true;
                for (StudyTask t : visibleTasks) {
                    if (t.getId() != null) selectedTaskIds.add(t.getId());
                }
            }
            updateSelectionUi();
        });
        btnBulkMove.setOnClickListener(v -> showBulkMoveDialog());
        btnBulkDelete.setOnClickListener(v -> confirmBulkDelete());
    }

    private void exitSelectionMode() {
        selectionMode = false;
        selectedTaskIds.clear();
        updateSelectionUi();
    }

    private void pruneMissingSelections() {
        if (selectedTaskIds.isEmpty()) return;
        Set<String> validIds = new HashSet<>();
        for (StudyTask t : tasks) {
            if (t.getId() != null) validIds.add(t.getId());
        }
        selectedTaskIds.retainAll(validIds);
        if (selectedTaskIds.isEmpty()) {
            selectionMode = false;
        }
    }

    private void updateSelectionUi() {
        boolean showBar = selectionMode && !selectedTaskIds.isEmpty();
        layoutBulkActionBar.setVisibility(showBar ? View.VISIBLE : View.GONE);
        if (showBar) {
            txtBulkCount.setText(getString(R.string.bulk_selected_count, selectedTaskIds.size()));
            btnBulkMove.setEnabled(true);
            btnBulkDelete.setEnabled(true);
        }
        adapter.setSelectionState(showBar, selectedTaskIds);
    }

    private void updateFilterChipCounts(@NonNull String today) {
        Map<FilterMode, Integer> counts = CardFilterEngine.countByFilter(tasks, today);
        chipAll.setText(getString(R.string.filter_count_format,
                getString(R.string.filter_all), counts.get(FilterMode.ALL)));
        chipDue.setText(getString(R.string.filter_count_format,
                getString(R.string.filter_due), counts.get(FilterMode.DUE)));
        chipOverdue.setText(getString(R.string.filter_count_format,
                getString(R.string.filter_overdue), counts.get(FilterMode.OVERDUE)));
        chipNew.setText(getString(R.string.filter_count_format,
                getString(R.string.filter_new), counts.get(FilterMode.NEW)));
        chipStarred.setText(getString(R.string.filter_count_format,
                getString(R.string.filter_starred), counts.get(FilterMode.STARRED)));
    }

    private int chipIdForMode(@NonNull FilterMode mode) {
        switch (mode) {
            case DUE: return R.id.chipFilterDue;
            case OVERDUE: return R.id.chipFilterOverdue;
            case NEW: return R.id.chipFilterNew;
            case STARRED: return R.id.chipFilterStarred;
            case ALL:
            default: return R.id.chipFilterAll;
        }
    }

    @NonNull
    private FilterMode modeForChipId(int chipId) {
        if (chipId == R.id.chipFilterDue) return FilterMode.DUE;
        if (chipId == R.id.chipFilterOverdue) return FilterMode.OVERDUE;
        if (chipId == R.id.chipFilterNew) return FilterMode.NEW;
        if (chipId == R.id.chipFilterStarred) return FilterMode.STARRED;
        return FilterMode.ALL;
    }

    @NonNull
    private List<StudyTask> snapshotSelectedTasks() {
        List<StudyTask> snapshots = new ArrayList<>();
        for (StudyTask t : tasks) {
            if (t.getId() != null && selectedTaskIds.contains(t.getId())) {
                snapshots.add(t.copy());
            }
        }
        return snapshots;
    }

    private void confirmDeleteTask(StudyTask task) {
        List<StudyTask> singleSnapshot = new ArrayList<>();
        singleSnapshot.add(task.copy());
        List<String> singleId = new ArrayList<>();
        singleId.add(task.getId());

        new AlertDialog.Builder(this)
                .setTitle(R.string.card_delete_title)
                .setMessage(getString(R.string.card_delete_confirm_message, task.getTitle()))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.menu_delete, (d, w) -> deleteTasksWithUndo(singleId, singleSnapshot))
                .show();
    }

    private void confirmBulkDelete() {
        List<StudyTask> snapshots = snapshotSelectedTasks();
        if (snapshots.isEmpty()) return;
        List<String> ids = new ArrayList<>(snapshots.size());
        for (StudyTask s : snapshots) {
            ids.add(s.getId());
        }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.bulk_delete_confirm_title, snapshots.size()))
                .setMessage(getString(R.string.bulk_delete_confirm_message))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.bulk_delete_action, (d, w) -> deleteTasksWithUndo(ids, snapshots))
                .show();
    }

    private void deleteTasksWithUndo(
            @NonNull List<String> ids,
            @NonNull List<StudyTask> snapshots
    ) {
        repo.deleteTasksBatch(ids, new FirestoreRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void data) {
                exitSelectionMode();
                String msg = snapshots.size() == 1
                        ? getString(R.string.card_deleted_feedback)
                        : getString(R.string.cards_deleted_feedback, snapshots.size());
                TaskDialogHelper.showStyledFeedbackWithAction(
                        SubjectTasksActivity.this,
                        msg,
                        getString(R.string.action_undo),
                        () -> repo.restoreTasksBatch(snapshots, new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void restored) {
                                TactileFeedback.playSuccess(recycler);
                                String restoreMsg = snapshots.size() == 1
                                        ? getString(R.string.card_restored_feedback)
                                        : getString(R.string.cards_restored_feedback, snapshots.size());
                                TaskDialogHelper.showStyledFeedback(SubjectTasksActivity.this, restoreMsg);
                            }

                            @Override
                            public void onError(String errorMessage) {
                                TaskDialogHelper.showStyledFeedback(
                                        SubjectTasksActivity.this,
                                        friendlySyncError(errorMessage, isDeviceOffline(SubjectTasksActivity.this)));
                            }
                        })
                );
            }

            @Override
            public void onError(String errorMessage) {
                TaskDialogHelper.showStyledFeedback(
                        SubjectTasksActivity.this,
                        friendlySyncError(errorMessage, isDeviceOffline(SubjectTasksActivity.this)));
            }
        });
    }

    private void showBulkMoveDialog() {
        List<StudyTask> snapshots = snapshotSelectedTasks();
        if (snapshots.isEmpty()) return;

        List<Subject> candidates = new ArrayList<>();
        for (Subject s : allSubjects) {
            if (s.getId() != null && !s.getId().equals(subjectId)) {
                candidates.add(s);
            }
        }
        if (candidates.isEmpty()) {
            TaskDialogHelper.showStyledFeedback(this, getString(R.string.bulk_move_no_other_subjects));
            return;
        }

        CharSequence[] labels = new CharSequence[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            labels[i] = candidates.get(i).getTitle();
        }

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.bulk_move_dialog_title, snapshots.size()))
                .setItems(labels, (dialog, which) -> {
                    Subject target = candidates.get(which);
                    List<String> ids = new ArrayList<>(snapshots.size());
                    for (StudyTask snap : snapshots) {
                        ids.add(snap.getId());
                    }
                    repo.moveTasksToSubjectBatch(ids, target.getId(), new FirestoreRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void data) {
                            exitSelectionMode();
                            TaskDialogHelper.showStyledFeedbackWithAction(
                                    SubjectTasksActivity.this,
                                    getString(R.string.cards_moved_feedback, snapshots.size(), target.getTitle()),
                                    getString(R.string.action_undo),
                                    () -> repo.restoreTaskSubjectsBatch(snapshots, new FirestoreRepository.Callback<Void>() {
                                        @Override
                                        public void onSuccess(Void restored) {
                                            TactileFeedback.playSuccess(recycler);
                                            TaskDialogHelper.showStyledFeedback(
                                                    SubjectTasksActivity.this,
                                                    getString(R.string.cards_move_undone_feedback));
                                        }

                                        @Override
                                        public void onError(String errorMessage) {
                                            TaskDialogHelper.showStyledFeedback(
                                                    SubjectTasksActivity.this,
                                                    friendlySyncError(errorMessage, isDeviceOffline(SubjectTasksActivity.this)));
                                        }
                                    })
                            );
                        }

                        @Override
                        public void onError(String errorMessage) {
                            TaskDialogHelper.showStyledFeedback(
                                    SubjectTasksActivity.this,
                                    friendlySyncError(errorMessage, isDeviceOffline(SubjectTasksActivity.this)));
                        }
                    });
                })
                .setNegativeButton(android.R.string.cancel, null)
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

    private String friendlySyncError(@Nullable String rawError, boolean offline) {
        if (offline) {
            return getString(R.string.sync_error_offline_cards);
        }
        if (rawError != null) {
            String lower = rawError.toLowerCase(Locale.US);
            if (lower.contains("not signed in") || lower.contains("unauthenticated")) {
                return getString(R.string.sync_error_session_expired);
            }
            if (lower.contains("permission")) {
                return getString(R.string.sync_error_permission);
            }
            if (lower.contains("unavailable") || lower.contains("network")
                    || lower.contains("offline") || lower.contains("timeout")
                    || lower.contains("resolve host")) {
                return getString(R.string.sync_error_unreachable);
            }
        }
        return getString(R.string.sync_error_generic_cards);
    }
}
