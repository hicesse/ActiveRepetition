package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.Sm2Algorithm;
import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;
import com.hicesse.activerepetition.notification.ReminderPreferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The Card Catalog 7-Column Month Card + Human-Readable Day Schedule.
 */
public class CalendarActivity extends AppCompatActivity {

    public static final String EXTRA_REVIEWED_DATES = "reviewed_dates";

    private FirestoreRepository repo;
    private TextView txtMonthTitle;
    private LinearLayout containerMonthGrid;
    private TextView txtSelectedDate;
    private TextView txtDayStatus;
    private MaterialButton btnReviewDay;
    private View layoutNoSubjects;
    private TextView txtDueEmpty;
    private TextView txtCompletedHeader;
    private View layoutLoading;
    private View layoutStatusBanner;
    private ImageView imgStatusIcon;
    private TextView txtStatusTitle;
    private TextView txtStatusMessage;
    private MaterialButton btnStatusRetry;

    private LedgerRowAdapter dueAdapter;
    private LedgerRowAdapter completedAdapter;

    private Typeface monoRegular;
    private Typeface monoSemiBold;

    private String todayStr;
    private String selectedDate;
    private int displayYear;
    private int displayMonthZero;
    private boolean hasLoadedSubjects = false;
    private boolean hasLoadedTasks = false;
    @Nullable
    private String syncErrorMessage = null;

    private final List<Subject> subjects = new ArrayList<>();
    private final Map<String, Subject> subjectMap = new HashMap<>();
    private final List<StudyTask> allTasks = new ArrayList<>();
    private final List<ReviewLog> dayLogs = new ArrayList<>();
    // Populated purely from already-loaded MainActivity review dates (no extra Firestore reads).
    private final Set<String> reviewedDates = new HashSet<>();

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;
    private ListenerRegistration dayLogsReg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootCalendar));
        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arBg);

        repo = new FirestoreRepository();
        todayStr = DateUtils.todayStr();
        selectedDate = todayStr;

        ArrayList<String> preloadedReviewed = getIntent().getStringArrayListExtra(EXTRA_REVIEWED_DATES);
        if (preloadedReviewed != null) {
            reviewedDates.addAll(preloadedReviewed);
        }

        monoRegular = ResourcesCompat.getFont(this, R.font.jetbrains_mono_regular);
        monoSemiBold = ResourcesCompat.getFont(this, R.font.jetbrains_mono_semibold);

        int[] ymd = DateUtils.parseYmd(todayStr);
        displayYear = ymd[0];
        displayMonthZero = ymd[1];

        txtMonthTitle = findViewById(R.id.txtMonthTitle);
        containerMonthGrid = findViewById(R.id.containerMonthGrid);
        txtSelectedDate = findViewById(R.id.txtCalendarSelectedDate);
        txtDayStatus = findViewById(R.id.txtCalendarDayStatus);
        btnReviewDay = findViewById(R.id.btnCalendarReviewDay);
        layoutNoSubjects = findViewById(R.id.layoutCalendarNoSubjects);
        txtDueEmpty = findViewById(R.id.txtCalendarDueEmpty);
        txtCompletedHeader = findViewById(R.id.txtCalendarCompletedHeader);
        layoutLoading = findViewById(R.id.layoutCalendarLoading);
        layoutStatusBanner = findViewById(R.id.layoutCalendarStatusBanner);
        imgStatusIcon = findViewById(R.id.imgCalendarStatusIcon);
        txtStatusTitle = findViewById(R.id.txtCalendarStatusTitle);
        txtStatusMessage = findViewById(R.id.txtCalendarStatusMessage);
        btnStatusRetry = findViewById(R.id.btnCalendarStatusRetry);

        RecyclerView rvDue = findViewById(R.id.recyclerCalendarDue);
        rvDue.setLayoutManager(new LinearLayoutManager(this));
        dueAdapter = new LedgerRowAdapter(new LedgerRowAdapter.TaskActionListener() {
            @Override
            public void onEditTask(StudyTask task) {
                TaskDialogHelper.showTaskDialog(CalendarActivity.this, repo, subjects, null, task, selectedDate);
            }

            @Override
            public void onDeleteTask(StudyTask task) {
                confirmDeleteTask(task);
            }
        });
        dueAdapter.setFlushHorizontal(true);
        rvDue.setAdapter(dueAdapter);

        RecyclerView rvCompleted = findViewById(R.id.recyclerCalendarCompleted);
        rvCompleted.setLayoutManager(new LinearLayoutManager(this));
        completedAdapter = new LedgerRowAdapter(null);
        completedAdapter.setFlushHorizontal(true);
        rvCompleted.setAdapter(completedAdapter);

        findViewById(R.id.btnCalendarBack).setOnClickListener(v -> finish());

        findViewById(R.id.btnPrevMonth).setOnClickListener(v -> {
            TactileFeedback.playTap(v);
            displayMonthZero--;
            if (displayMonthZero < 0) {
                displayMonthZero = 11;
                displayYear--;
            }
            renderMonthGrid();
        });

        findViewById(R.id.btnNextMonth).setOnClickListener(v -> {
            TactileFeedback.playTap(v);
            displayMonthZero++;
            if (displayMonthZero > 11) {
                displayMonthZero = 0;
                displayYear++;
            }
            renderMonthGrid();
        });

        btnReviewDay.setOnClickListener(v -> {
            TactileFeedback.playTap(v);
            Intent intent = new Intent(this, ReviewActivity.class);
            intent.putExtra(ReviewActivity.EXTRA_MODE, ReviewActivity.MODE_SINGLE_DATE);
            intent.putExtra(ReviewActivity.EXTRA_DATE, selectedDate);
            intent.putExtra(ReviewActivity.EXTRA_AUTO_START, true);
            startActivity(intent);
        });
        TactileFeedback.attachPressSpring(btnReviewDay);

        findViewById(R.id.btnCalendarAddTask).setOnClickListener(v -> {
            if (subjects.isEmpty()) {
                SubjectDialogHelper.showSubjectDialog(this, repo, null);
            } else {
                TaskDialogHelper.showTaskDialog(this, repo, subjects, null, null, selectedDate);
            }
        });

        findViewById(R.id.btnCalendarCreateSubject).setOnClickListener(v ->
                SubjectDialogHelper.showSubjectDialog(this, repo, null));

        findViewById(R.id.btnCalendarReturn).setOnClickListener(v -> finish());

        btnStatusRetry.setOnClickListener(v -> {
            if (isDeviceOffline(this)) {
                TaskDialogHelper.showStyledFeedback(
                        this, "Still offline. Check your connection and try again.");
                refreshSyncStateUi();
                renderSelectedDay();
                return;
            }
            syncErrorMessage = null;
            hasLoadedSubjects = false;
            hasLoadedTasks = false;
            attachListeners();
            refreshSyncStateUi();
            renderSelectedDay();
        });

        renderMonthGrid();
        renderSelectedDay();
    }

    @Override
    protected void onStart() {
        super.onStart();
        todayStr = DateUtils.todayStr();
        attachListeners();
        refreshSyncStateUi();
        renderSelectedDay();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshSyncStateUi();
        renderSelectedDay();
    }

    @Override
    protected void onStop() {
        super.onStop();
        detachListeners();
    }

    private void detachListeners() {
        if (subjectsReg != null) { subjectsReg.remove(); subjectsReg = null; }
        if (tasksReg != null) { tasksReg.remove(); tasksReg = null; }
        if (dayLogsReg != null) { dayLogsReg.remove(); dayLogsReg = null; }
    }

    private void attachListeners() {
        detachListeners();

        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                hasLoadedSubjects = true;
                syncErrorMessage = null;
                subjects.clear();
                subjects.addAll(items);
                subjectMap.clear();
                for (Subject s : items) {
                    subjectMap.put(s.getId(), s);
                }
                refreshSyncStateUi();
                renderMonthGrid();
                renderSelectedDay();
            }

            @Override
            public void onError(String errorMessage) {
                hasLoadedSubjects = true;
                syncErrorMessage = errorMessage;
                refreshSyncStateUi();
                renderSelectedDay();
            }
        });

        tasksReg = repo.listenAllTasks(new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                hasLoadedTasks = true;
                syncErrorMessage = null;
                allTasks.clear();
                allTasks.addAll(items);
                ReminderPreferences.cacheTaskSchedule(CalendarActivity.this, items);
                refreshSyncStateUi();
                renderMonthGrid();
                renderSelectedDay();
            }

            @Override
            public void onError(String errorMessage) {
                hasLoadedTasks = true;
                syncErrorMessage = errorMessage;
                refreshSyncStateUi();
                renderSelectedDay();
            }
        });

        attachDayLogsListener();
    }

    private boolean isInitialLoadPending() {
        return !hasLoadedSubjects || !hasLoadedTasks;
    }

    private void refreshSyncStateUi() {
        boolean offline = isDeviceOffline(this);
        boolean hasAnyData = !subjects.isEmpty() || !allTasks.isEmpty();

        if (syncErrorMessage != null) {
            layoutLoading.setVisibility(View.GONE);
            showStatusBanner(
                    true,
                    "Couldn't sync schedule",
                    friendlySyncError(syncErrorMessage, offline),
                    "Try again");
            return;
        }

        if (offline) {
            layoutLoading.setVisibility(View.GONE);
            if (!hasAnyData) {
                showStatusBanner(
                        false,
                        "You're offline",
                        "Reconnect to sync your calendar and scheduled cards.",
                        "Try again");
            } else {
                showStatusBanner(
                        false,
                        "You're offline",
                        "Showing saved schedule. Changes will sync when you reconnect.",
                        "Retry");
            }
            return;
        }

        layoutStatusBanner.setVisibility(View.GONE);
        layoutLoading.setVisibility(isInitialLoadPending() && !hasAnyData ? View.VISIBLE : View.GONE);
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

    private void attachDayLogsListener() {
        if (dayLogsReg != null) {
            dayLogsReg.remove();
            dayLogsReg = null;
        }
        dayLogs.clear();
        dayLogsReg = repo.listenReviewLogsForDate(selectedDate, new FirestoreRepository.ListListener<ReviewLog>() {
            @Override
            public void onUpdate(List<ReviewLog> items) {
                dayLogs.clear();
                dayLogs.addAll(items);
                if (!items.isEmpty() && reviewedDates.add(selectedDate)) {
                    renderMonthGrid();
                }
                renderSelectedDay();
            }

            @Override
            public void onError(String errorMessage) {
                // Non-fatal
            }
        });
    }

    private void renderMonthGrid() {
        String monthTitle = HumanCopyFormatter.formatMonthYear(this, displayYear, displayMonthZero);
        txtMonthTitle.setText(monthTitle);
        containerMonthGrid.removeAllViews();

        Map<String, Set<String>> dotsByDate = new HashMap<>();
        Map<String, Integer> countsByDate = new HashMap<>();
        for (StudyTask t : allTasks) {
            String nr = t.getNextReview();
            if (nr == null) continue;
            countsByDate.put(nr, countsByDate.getOrDefault(nr, 0) + 1);
            Set<String> set = dotsByDate.get(nr);
            if (set == null) {
                set = new LinkedHashSet<>();
                dotsByDate.put(nr, set);
            }
            if (set.size() < 3) {
                Subject s = subjectMap.get(t.getSubjectId());
                set.add(s != null ? s.getColor() : ColorUtils.SUBJECT_COLORS[0]);
            }
        }

        float d = getResources().getDisplayMetrics().density;
        int offset = DateUtils.firstDayOfMonthSundayOffset(displayYear, displayMonthZero);
        int daysCount = DateUtils.daysInMonth(displayYear, displayMonthZero);
        int totalCells = ((offset + daysCount + 6) / 7) * 7;

        int ink = ThemeColors.resolve(this, R.attr.arTextPrimary);
        int onInk = ThemeColors.resolve(this, R.attr.arOnInk);
        int surface = ThemeColors.resolve(this, R.attr.arSurface);
        int primary = ThemeColors.resolve(this, R.attr.arPrimary);
        int accentTint = ThemeColors.resolve(this, R.attr.arAccentTint);
        int completedColor = ThemeColors.resolve(this, R.attr.arCompletedFg);

        LinearLayout currentRow = null;
        for (int i = 0; i < totalCells; i++) {
            if (i % 7 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setWeightSum(7f);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = (int) (4 * d);
                containerMonthGrid.addView(currentRow, rLp);
            }

            int dayNum = i - offset + 1;
            if (dayNum < 1 || dayNum > daysCount) {
                View spacer = new View(this);
                currentRow.addView(spacer, new LinearLayout.LayoutParams(0, (int) (46 * d), 1f));
                continue;
            }

            String dateStr = DateUtils.formatFromYmd(displayYear, displayMonthZero, dayNum);
            boolean isSelected = dateStr.equals(selectedDate);
            boolean isToday = dateStr.equals(todayStr);
            boolean isPast = dateStr.compareTo(todayStr) < 0;
            boolean hasPastCompleted = isPast && reviewedDates.contains(dateStr);
            Set<String> dots = dotsByDate.get(dateStr);
            int scheduledCount = countsByDate.getOrDefault(dateStr, 0);

            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, (int) (5 * d), 0, (int) (5 * d));

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(12 * d);
            if (isSelected) {
                bg.setColor(primary);
            } else if (isToday) {
                bg.setColor(surface);
                bg.setStroke((int) (1.5f * d), primary);
            } else if (isPast && dots != null && !dots.isEmpty()) {
                bg.setColor(accentTint);
            } else {
                bg.setColor(Color.TRANSPARENT);
            }
            cell.setBackground(bg);

            TextView tvDay = new TextView(this);
            tvDay.setText(String.valueOf(dayNum));
            tvDay.setTextSize(13f);
            tvDay.setGravity(Gravity.CENTER);
            Typeface tf = (isSelected || isToday) ? monoSemiBold : monoRegular;
            if (tf != null) tvDay.setTypeface(tf);
            tvDay.setTextColor(isSelected ? Color.WHITE : ink);
            cell.addView(tvDay);

            LinearLayout dotsRow = new LinearLayout(this);
            dotsRow.setOrientation(LinearLayout.HORIZONTAL);
            dotsRow.setGravity(Gravity.CENTER);
            dotsRow.setMinimumHeight((int) (7 * d));
            if (dots != null && !dots.isEmpty()) {
                for (String hex : dots) {
                    View dot = new View(this);
                    GradientDrawable dotBg = new GradientDrawable();
                    dotBg.setShape(GradientDrawable.OVAL);
                    dotBg.setColor(isSelected ? Color.WHITE : ColorUtils.resolveAccentColor(this, hex, primary));
                    dot.setBackground(dotBg);
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams((int) (5 * d), (int) (5 * d));
                    dlp.setMargins((int) (1.5f * d), (int) (2 * d), (int) (1.5f * d), 0);
                    dotsRow.addView(dot, dlp);
                }
            } else if (hasPastCompleted) {
                // Subtle completed-review tick bar for past days with logged reviews
                View tick = new View(this);
                GradientDrawable tickBg = new GradientDrawable();
                tickBg.setShape(GradientDrawable.RECTANGLE);
                tickBg.setCornerRadius(2 * d);
                tickBg.setColor(isSelected ? Color.WHITE : completedColor);
                tick.setBackground(tickBg);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams((int) (14 * d), (int) (2.5f * d));
                tlp.setMargins(0, (int) (3 * d), 0, 0);
                dotsRow.addView(tick, tlp);
            }
            cell.addView(dotsRow);

            StringBuilder desc = new StringBuilder(
                    HumanCopyFormatter.formatDisplayDate(this, dateStr));
            if (isToday) desc.append(getString(R.string.calendar_cell_today_suffix));
            if (isSelected) desc.append(getString(R.string.calendar_cell_selected_suffix));
            if (scheduledCount == 1) {
                desc.append(getString(R.string.calendar_cell_one_scheduled));
            } else if (scheduledCount > 1) {
                desc.append(getString(R.string.calendar_cell_many_scheduled, scheduledCount));
            }
            if (hasPastCompleted) {
                desc.append(getString(R.string.calendar_cell_has_completed));
            }
            cell.setContentDescription(desc.toString());

            cell.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
                selectedDate = dateStr;
                attachDayLogsListener();
                renderMonthGrid();
                renderSelectedDay();
            });

            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, (int) (46 * d), 1f);
            cLp.setMargins((int) (1.5f * d), 0, (int) (1.5f * d), 0);
            currentRow.addView(cell, cLp);
        }
    }

    private void renderSelectedDay() {
        txtSelectedDate.setText(HumanCopyFormatter.formatDisplayDate(this, selectedDate));

        boolean isFuture = selectedDate.compareTo(todayStr) > 0;
        boolean isToday = selectedDate.equals(todayStr);
        boolean offline = isDeviceOffline(this);
        boolean hasAnyData = !subjects.isEmpty() || !allTasks.isEmpty();

        List<LedgerRowAdapter.RowItem> dueRows = new ArrayList<>();
        for (StudyTask task : allTasks) {
            if (!selectedDate.equals(task.getNextReview())) continue;
            Subject sub = subjectMap.get(task.getSubjectId());
            String statusLabel = getString(isFuture
                    ? R.string.card_status_scheduled
                    : (isToday ? R.string.card_status_due : R.string.card_status_overdue));
            int statusColor = isFuture ? R.attr.arTextMuted
                    : (isToday ? R.attr.arPrimaryText : R.attr.arAccent);
            String meta = isFuture || isToday
                    ? HumanCopyFormatter.formatTaskMeta(this, task)
                    : HumanCopyFormatter.formatOverdueMeta(this, task, todayStr)
                            + " · " + HumanCopyFormatter.formatTaskMeta(this, task);
            dueRows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : getString(R.string.sheet_card_subject_label),
                    sub != null ? sub.getColor() : ColorUtils.SUBJECT_COLORS[0],
                    statusLabel,
                    statusColor,
                    task.getTitle(),
                    task.getNotes(),
                    meta,
                    task
            ));
        }

        boolean canReview = !isFuture && !dueRows.isEmpty();
        if (isInitialLoadPending() && !hasAnyData && !offline && syncErrorMessage == null) {
            txtDayStatus.setText(R.string.calendar_status_syncing);
        } else if (offline && !hasAnyData) {
            txtDayStatus.setText(R.string.calendar_status_offline);
        } else if (isFuture) {
            txtDayStatus.setText(dueRows.size() == 1
                    ? getString(R.string.calendar_future_one_locked)
                    : getString(R.string.calendar_future_many_locked, dueRows.size()));
        } else if (isToday) {
            txtDayStatus.setText(getString(
                    R.string.calendar_today_status_format, dueRows.size(), dayLogs.size()));
        } else {
            txtDayStatus.setText(getString(
                    R.string.calendar_past_status_format, dueRows.size(), dayLogs.size()));
        }

        if (canReview) {
            btnReviewDay.setVisibility(View.VISIBLE);
            btnReviewDay.setText(getString(R.string.calendar_begin_review_count, dueRows.size()));
        } else {
            btnReviewDay.setVisibility(View.GONE);
        }

        // Hide premature empty cards until initial load finishes, or while offline/error with 0 items
        if ((isInitialLoadPending() && !hasAnyData) || ((offline || syncErrorMessage != null) && !hasAnyData)) {
            layoutNoSubjects.setVisibility(View.GONE);
            txtDueEmpty.setVisibility(View.GONE);
        } else if (subjects.isEmpty()) {
            layoutNoSubjects.setVisibility(View.VISIBLE);
            txtDueEmpty.setVisibility(View.GONE);
        } else {
            layoutNoSubjects.setVisibility(View.GONE);
            txtDueEmpty.setVisibility(dueRows.isEmpty() ? View.VISIBLE : View.GONE);
        }
        dueAdapter.submitList(dueRows);

        List<LedgerRowAdapter.RowItem> completedRows = new ArrayList<>();
        for (ReviewLog log : dayLogs) {
            Subject sub = subjectMap.get(log.getSubjectId());
            String meta = HumanCopyFormatter.formatCompletedMeta(this, log, todayStr);
            String qualityLabel = HumanCopyFormatter.formatQualityLabel(this, log.getQuality());
            completedRows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : getString(R.string.card_reviewed_fallback),
                    sub != null ? sub.getColor() : ColorUtils.SUBJECT_COLORS[0],
                    qualityLabel,
                    R.attr.arCompletedFg,
                    log.getTaskTitle() != null
                            ? log.getTaskTitle()
                            : getString(R.string.calendar_reviewed_card_fallback),
                    null,
                    meta,
                    null,
                    true
            ));
        }

        txtCompletedHeader.setVisibility(completedRows.isEmpty() ? View.GONE : View.VISIBLE);
        txtCompletedHeader.setText(getString(R.string.calendar_done_on_day_count_format, completedRows.size()));
        completedAdapter.submitList(completedRows);
    }

    private void confirmDeleteTask(StudyTask task) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.card_delete_title)
                .setMessage(getString(R.string.card_delete_confirm_message, task.getTitle()))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.menu_delete, (d, w) ->
                        repo.deleteTask(task.getId(), new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                TaskDialogHelper.showStyledFeedback(
                                        CalendarActivity.this, getString(R.string.card_deleted_feedback));
                            }

                            @Override
                            public void onError(String errorMessage) {
                                TaskDialogHelper.showStyledFeedback(
                                        CalendarActivity.this,
                                        friendlySyncError(errorMessage, isDeviceOffline(CalendarActivity.this)));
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
            return "You're offline. Reconnect to sync your calendar.";
        }
        if (rawError != null) {
            String lower = rawError.toLowerCase(Locale.US);
            if (lower.contains("not signed in") || lower.contains("unauthenticated")) {
                return "Your session expired. Sign in again to load your schedule.";
            }
            if (lower.contains("permission")) {
                return "We couldn't verify access to your schedule. Try again shortly.";
            }
            if (lower.contains("unavailable") || lower.contains("network")
                    || lower.contains("offline") || lower.contains("timeout")
                    || lower.contains("resolve host")) {
                return "Couldn't reach the server. Check your connection and try again.";
            }
        }
        return "Couldn't load your schedule right now. Check your connection and try again.";
    }
}
