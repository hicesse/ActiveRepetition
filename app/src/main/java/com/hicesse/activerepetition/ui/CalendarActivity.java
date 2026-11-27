package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Swiss Typographic 7-Column Month Grid + RecyclerView Day Detail Ledger.
 */
public class CalendarActivity extends AppCompatActivity {

    private FirestoreRepository repo;
    private TextView txtMonthTitle;
    private LinearLayout containerMonthGrid;
    private TextView txtSelectedDate;
    private TextView txtDayStatus;
    private MaterialButton btnReviewDay;
    private TextView txtDueEmpty;
    private TextView txtCompletedHeader;

    private LedgerRowAdapter dueAdapter;
    private LedgerRowAdapter completedAdapter;

    private String todayStr;
    private String selectedDate;
    private int displayYear;
    private int displayMonthZero;

    private final List<Subject> subjects = new ArrayList<>();
    private final Map<String, Subject> subjectMap = new HashMap<>();
    private final List<StudyTask> allTasks = new ArrayList<>();
    private final List<ReviewLog> dayLogs = new ArrayList<>();

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;
    private ListenerRegistration dayLogsReg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootCalendar));

        repo = new FirestoreRepository();
        todayStr = DateUtils.todayStr();
        selectedDate = todayStr;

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
        rvDue.setAdapter(dueAdapter);

        RecyclerView rvCompleted = findViewById(R.id.recyclerCalendarCompleted);
        rvCompleted.setLayoutManager(new LinearLayoutManager(this));
        completedAdapter = new LedgerRowAdapter(null);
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
                Toast.makeText(this, "Create a subject first from the Subjects tab.", Toast.LENGTH_SHORT).show();
            } else {
                TaskDialogHelper.showTaskDialog(this, repo, subjects, null, null, selectedDate);
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        todayStr = DateUtils.todayStr();

        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                subjects.clear();
                subjects.addAll(items);
                subjectMap.clear();
                for (Subject s : items) {
                    subjectMap.put(s.getId(), s);
                }
                renderMonthGrid();
                renderSelectedDay();
            }

            @Override
            public void onError(String errorMessage) {
                Toast.makeText(CalendarActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });

        tasksReg = repo.listenAllTasks(new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                allTasks.clear();
                allTasks.addAll(items);
                ReminderPreferences.cacheTaskSchedule(CalendarActivity.this, items);
                renderMonthGrid();
                renderSelectedDay();
            }

            @Override
            public void onError(String errorMessage) {
                Toast.makeText(CalendarActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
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
                renderSelectedDay();
            }

            @Override
            public void onError(String errorMessage) {
                // Non-fatal
            }
        });
    }

    private void renderMonthGrid() {
        txtMonthTitle.setText(DateUtils.formatMonthYear(displayYear, displayMonthZero).toUpperCase(Locale.US));
        containerMonthGrid.removeAllViews();

        Map<String, Set<String>> dotsByDate = new HashMap<>();
        for (StudyTask t : allTasks) {
            String nr = t.getNextReview();
            if (nr == null) continue;
            Set<String> set = dotsByDate.get(nr);
            if (set == null) {
                set = new LinkedHashSet<>();
                dotsByDate.put(nr, set);
            }
            if (set.size() < 3) {
                Subject s = subjectMap.get(t.getSubjectId());
                set.add(s != null ? s.getColor() : "#1B4332");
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
                currentRow.addView(spacer, new LinearLayout.LayoutParams(0, (int) (48 * d), 1f));
                continue;
            }

            String dateStr = DateUtils.formatFromYmd(displayYear, displayMonthZero, dayNum);
            boolean isSelected = dateStr.equals(selectedDate);
            boolean isToday = dateStr.equals(todayStr);
            boolean isPast = dateStr.compareTo(todayStr) < 0;
            Set<String> dots = dotsByDate.get(dateStr);

            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, (int) (6 * d), 0, (int) (6 * d));

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(8 * d);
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
            tvDay.setTextSize(14f);
            tvDay.setGravity(Gravity.CENTER);
            if (isSelected || isToday) {
                tvDay.setTypeface(null, android.graphics.Typeface.BOLD);
            }
            tvDay.setTextColor(isSelected ? onInk : ink);
            cell.addView(tvDay);

            LinearLayout dotsRow = new LinearLayout(this);
            dotsRow.setOrientation(LinearLayout.HORIZONTAL);
            dotsRow.setGravity(Gravity.CENTER);
            dotsRow.setMinimumHeight((int) (7 * d));
            if (dots != null) {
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
            }
            cell.addView(dotsRow);

            cell.setOnClickListener(v -> {
                selectedDate = dateStr;
                attachDayLogsListener();
                renderMonthGrid();
                renderSelectedDay();
            });

            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, (int) (48 * d), 1f);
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
                    : (isToday ? R.color.ar_primary : R.color.ar_accent);
            String meta = String.format(Locale.US, "%dd · EF %.2f · %dr",
                    task.getIntervalDays(), task.getEaseFactor(), task.getRepetitions());
            dueRows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "SUBJECT",
                    sub != null ? sub.getColor() : "#1B4332",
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
            txtDayStatus.setText("FUTURE PREVIEW (LOCKED) · " + dueRows.size() + " SCHEDULED");
        } else if (isToday) {
            txtDayStatus.setText("TODAY · " + dueRows.size() + " DUE · " + dayLogs.size() + " COMPLETED");
        } else {
            txtDayStatus.setText("PAST · " + dueRows.size() + " OVERDUE · " + dayLogs.size() + " COMPLETED");
        }

        if (canReview) {
            btnReviewDay.setVisibility(View.VISIBLE);
            btnReviewDay.setText("Begin Review (" + dueRows.size() + ")");
        } else {
            btnReviewDay.setVisibility(View.GONE);
        }

        txtDueEmpty.setVisibility(dueRows.isEmpty() ? View.VISIBLE : View.GONE);
        dueAdapter.submitList(dueRows);

        List<LedgerRowAdapter.RowItem> completedRows = new ArrayList<>();
        for (ReviewLog log : dayLogs) {
            Subject sub = subjectMap.get(log.getSubjectId());
            String meta = String.format(Locale.US, "%s · next %s (%dd) · EF %.2f",
                    Sm2Algorithm.qualityLabel(log.getQuality()),
                    log.getNextReview(),
                    log.getIntervalDays(),
                    log.getEaseFactor());
            completedRows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "REVIEWED",
                    sub != null ? sub.getColor() : "#57534E",
                    "Q" + log.getQuality() + " · " + Sm2Algorithm.qualityLabel(log.getQuality()).toUpperCase(Locale.US),
                    R.color.ar_success,
                    log.getTaskTitle() != null ? log.getTaskTitle() : "Completed Task",
                    null,
                    meta,
                    null
            ));
        }

        txtCompletedHeader.setVisibility(completedRows.isEmpty() ? View.GONE : View.VISIBLE);
        txtCompletedHeader.setText("COMPLETED (" + completedRows.size() + ")");
        completedAdapter.submitList(completedRows);
    }

    private void confirmDeleteTask(StudyTask task) {
        new AlertDialog.Builder(this)
                .setTitle("Delete task")
                .setMessage("Delete \"" + task.getTitle() + "\"?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        repo.deleteTask(task.getId(), new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                Toast.makeText(CalendarActivity.this, "Task deleted.", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String errorMessage) {
                                Toast.makeText(CalendarActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        }))
                .show();
    }
}
