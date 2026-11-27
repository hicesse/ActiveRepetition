package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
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
    private TextView txtDueEmpty;
    private TextView txtCompletedHeader;
    private View layoutLoading;
    private TextView txtError;

    private LedgerRowAdapter dueAdapter;
    private LedgerRowAdapter completedAdapter;

    private Typeface monoRegular;
    private Typeface monoSemiBold;

    private String todayStr;
    private String selectedDate;
    private int displayYear;
    private int displayMonthZero;
    private boolean hasLoadedTasks = false;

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
        WindowInsetsHelper.setStatusBarColor(this, R.color.ar_bg);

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
        txtDueEmpty = findViewById(R.id.txtCalendarDueEmpty);
        txtCompletedHeader = findViewById(R.id.txtCalendarCompletedHeader);
        layoutLoading = findViewById(R.id.layoutCalendarLoading);
        txtError = findViewById(R.id.txtCalendarError);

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
            displayMonthZero--;
            if (displayMonthZero < 0) {
                displayMonthZero = 11;
                displayYear--;
            }
            renderMonthGrid();
        });

        findViewById(R.id.btnNextMonth).setOnClickListener(v -> {
            displayMonthZero++;
            if (displayMonthZero > 11) {
                displayMonthZero = 0;
                displayYear++;
            }
            renderMonthGrid();
        });

        btnReviewDay.setOnClickListener(v -> {
            Intent intent = new Intent(this, ReviewActivity.class);
            intent.putExtra(ReviewActivity.EXTRA_MODE, ReviewActivity.MODE_SINGLE_DATE);
            intent.putExtra(ReviewActivity.EXTRA_DATE, selectedDate);
            intent.putExtra(ReviewActivity.EXTRA_AUTO_START, true);
            startActivity(intent);
        });

        findViewById(R.id.btnCalendarAddTask).setOnClickListener(v -> {
            if (subjects.isEmpty()) {
                TaskDialogHelper.showStyledFeedback(this, "Create a subject first from the Subjects tab.");
            } else {
                TaskDialogHelper.showTaskDialog(this, repo, subjects, null, null, selectedDate);
            }
        });

        renderMonthGrid();
        renderSelectedDay();
    }

    @Override
    protected void onStart() {
        super.onStart();
        todayStr = DateUtils.todayStr();
        if (!hasLoadedTasks && layoutLoading != null) {
            layoutLoading.setVisibility(View.VISIBLE);
        }

        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                subjects.clear();
                subjects.addAll(items);
                subjectMap.clear();
                for (Subject s : items) {
                    subjectMap.put(s.getId(), s);
                }
                if (txtError != null) txtError.setVisibility(View.GONE);
                renderMonthGrid();
                renderSelectedDay();
            }

            @Override
            public void onError(String errorMessage) {
                showErrorBanner(errorMessage);
            }
        });

        tasksReg = repo.listenAllTasks(new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                hasLoadedTasks = true;
                if (layoutLoading != null) layoutLoading.setVisibility(View.GONE);
                if (txtError != null) txtError.setVisibility(View.GONE);
                allTasks.clear();
                allTasks.addAll(items);
                ReminderPreferences.cacheTaskSchedule(CalendarActivity.this, items);
                renderMonthGrid();
                renderSelectedDay();
            }

            @Override
            public void onError(String errorMessage) {
                if (layoutLoading != null) layoutLoading.setVisibility(View.GONE);
                showErrorBanner(errorMessage);
            }
        });

        attachDayLogsListener();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (subjectsReg != null) { subjectsReg.remove(); subjectsReg = null; }
        if (tasksReg != null) { tasksReg.remove(); tasksReg = null; }
        if (dayLogsReg != null) { dayLogsReg.remove(); dayLogsReg = null; }
    }

    private void showErrorBanner(String message) {
        if (txtError == null) return;
        txtError.setText(message != null ? message : "Unable to load schedule.");
        txtError.setVisibility(View.VISIBLE);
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
        String monthTitle = DateUtils.formatMonthYear(displayYear, displayMonthZero);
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

        int ink = ContextCompat.getColor(this, R.color.ar_text_primary);
        int onInk = ContextCompat.getColor(this, R.color.ar_on_ink);
        int surface = ContextCompat.getColor(this, R.color.ar_surface);
        int primary = ContextCompat.getColor(this, R.color.ar_primary);
        int accentTint = ContextCompat.getColor(this, R.color.ar_accent_tint);
        int completedColor = ContextCompat.getColor(this, R.color.ar_completed_fg);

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
            bg.setCornerRadius(10 * d);
            if (isSelected) {
                bg.setColor(ink);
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
            tvDay.setTextColor(isSelected ? onInk : ink);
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
                    dotBg.setColor(isSelected ? onInk : ColorUtils.resolveAccentColor(this, hex, primary));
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
                tickBg.setColor(isSelected ? onInk : completedColor);
                tick.setBackground(tickBg);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams((int) (14 * d), (int) (2.5f * d));
                tlp.setMargins(0, (int) (3 * d), 0, 0);
                dotsRow.addView(tick, tlp);
            }
            cell.addView(dotsRow);

            StringBuilder desc = new StringBuilder(DateUtils.formatDisplayDate(dateStr));
            if (isToday) desc.append(", today");
            if (isSelected) desc.append(", selected");
            if (scheduledCount > 0) {
                desc.append(", ").append(scheduledCount).append(scheduledCount == 1 ? " card scheduled" : " cards scheduled");
            }
            if (hasPastCompleted) {
                desc.append(", has completed reviews");
            }
            cell.setContentDescription(desc.toString());

            cell.setOnClickListener(v -> {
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
        txtSelectedDate.setText(DateUtils.formatDisplayDate(selectedDate));

        boolean isFuture = selectedDate.compareTo(todayStr) > 0;
        boolean isToday = selectedDate.equals(todayStr);

        List<LedgerRowAdapter.RowItem> dueRows = new ArrayList<>();
        for (StudyTask task : allTasks) {
            if (!selectedDate.equals(task.getNextReview())) continue;
            Subject sub = subjectMap.get(task.getSubjectId());
            String statusLabel = isFuture ? "SCHEDULED" : (isToday ? "DUE" : "OVERDUE");
            int statusColor = isFuture ? R.color.ar_text_muted
                    : (isToday ? R.color.ar_primary_text : R.color.ar_accent);
            String meta = isFuture || isToday
                    ? HumanCopyFormatter.formatTaskMeta(task)
                    : HumanCopyFormatter.formatOverdueMeta(task, todayStr) + " · " + HumanCopyFormatter.formatTaskMeta(task);
            dueRows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "SUBJECT",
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
        if (isFuture) {
            String noun = dueRows.size() == 1 ? "card" : "cards";
            txtDayStatus.setText("Future preview · " + dueRows.size() + " " + noun + " scheduled (locked until due)");
        } else if (isToday) {
            txtDayStatus.setText("Today · " + dueRows.size() + " due · " + dayLogs.size() + " done");
        } else {
            txtDayStatus.setText("Past day · " + dueRows.size() + " overdue · " + dayLogs.size() + " done");
        }

        if (canReview) {
            btnReviewDay.setVisibility(View.VISIBLE);
            btnReviewDay.setText("Begin review (" + dueRows.size() + ")");
        } else {
            btnReviewDay.setVisibility(View.GONE);
        }

        txtDueEmpty.setVisibility(dueRows.isEmpty() ? View.VISIBLE : View.GONE);
        dueAdapter.submitList(dueRows);

        List<LedgerRowAdapter.RowItem> completedRows = new ArrayList<>();
        for (ReviewLog log : dayLogs) {
            Subject sub = subjectMap.get(log.getSubjectId());
            String meta = HumanCopyFormatter.formatCompletedMeta(log, todayStr);
            String qualityLabel = Sm2Algorithm.qualityLabel(log.getQuality());
            completedRows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "REVIEWED",
                    sub != null ? sub.getColor() : ColorUtils.SUBJECT_COLORS[0],
                    qualityLabel,
                    R.color.ar_completed_fg,
                    log.getTaskTitle() != null ? log.getTaskTitle() : "Reviewed card",
                    null,
                    meta,
                    null,
                    true
            ));
        }

        txtCompletedHeader.setVisibility(completedRows.isEmpty() ? View.GONE : View.VISIBLE);
        txtCompletedHeader.setText("DONE ON THIS DAY (" + completedRows.size() + ")");
        completedAdapter.submitList(completedRows);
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
                                TaskDialogHelper.showStyledFeedback(CalendarActivity.this, "Card deleted");
                            }

                            @Override
                            public void onError(String errorMessage) {
                                TaskDialogHelper.showStyledFeedback(CalendarActivity.this, errorMessage);
                            }
                        }))
                .show();
    }
}
