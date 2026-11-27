package com.hicesse.activerepetition.ui;

import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.Sm2Algorithm;
import com.hicesse.activerepetition.domain.StreakCalculator;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;
import com.hicesse.activerepetition.notification.ReminderPreferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Physical Index Card Active Recall Desk.
 */
public class ReviewActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_AUTO_START = "auto_start";

    public static final String MODE_HUB = "hub";
    public static final String MODE_TODAY = "today";
    public static final String MODE_OVERDUE = "overdue";
    public static final String MODE_SINGLE_DATE = "single_date";

    private static final class HistoryItem {
        final StudyTask task;
        final int quality;
        final Sm2Algorithm.Result result;

        HistoryItem(StudyTask task, int quality, Sm2Algorithm.Result result) {
            this.task = task;
            this.quality = quality;
            this.result = result;
        }
    }

    private FirestoreRepository repo;
    private String todayStr;
    private String mode;
    private String targetDate;
    private boolean autoStartPending;

    private TextView txtLoading;
    private LinearLayout layoutError;
    private TextView txtErrorMsg;
    private LinearLayout layoutAllCaughtUp;
    private TextView txtCaughtUpSub;
    private TextView txtNextUpcoming;
    private LinearLayout layoutHub;
    private Button btnTabToday;
    private Button btnTabOverdue;
    private Button btnHubStartSession;
    private LedgerRowAdapter hubFallbackAdapter;

    private LinearLayout layoutSession;
    private ProgressBar progressBar;
    private TextView txtProgress;
    private View viewCardSubjectBand;
    private TextView txtCardSubjectLabel;
    private TextView txtCardTitle;
    private TextView txtCardNotes;
    private TextView txtCardMeta;
    private final Button[] rateButtons = new Button[6];

    private LinearLayout layoutSummary;
    private TextView txtSummaryStats;
    private LedgerRowAdapter summaryAdapter;

    private final Map<String, Subject> subjectMap = new HashMap<>();
    private final List<StudyTask> allTasks = new ArrayList<>();
    private final List<StudyTask> todayTasks = new ArrayList<>();
    private final List<StudyTask> overdueTasks = new ArrayList<>();
    private final List<StudyTask> singleDateTasks = new ArrayList<>();

    private String activeHubTab = MODE_TODAY;
    private boolean inSession = false;
    private boolean isCompleted = false;
    private boolean submitting = false;
    private boolean dataLoaded = false;

    private final List<StudyTask> sessionQueue = new ArrayList<>();
    private final List<HistoryItem> sessionHistory = new ArrayList<>();
    private int currentIndex = 0;

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_review);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootReview));

        findViewById(R.id.btnReviewBack).setOnClickListener(v -> finish());

        repo = new FirestoreRepository();
        todayStr = DateUtils.todayStr();
        mode = getIntent().getStringExtra(EXTRA_MODE);
        if (mode == null) mode = MODE_HUB;
        targetDate = getIntent().getStringExtra(EXTRA_DATE);
        autoStartPending = getIntent().getBooleanExtra(EXTRA_AUTO_START, false);

        if (MODE_OVERDUE.equals(mode)) {
            activeHubTab = MODE_OVERDUE;
        }

        txtLoading = findViewById(R.id.txtReviewLoading);
        layoutError = findViewById(R.id.layoutReviewError);
        txtErrorMsg = findViewById(R.id.txtReviewErrorMsg);
        layoutAllCaughtUp = findViewById(R.id.layoutAllCaughtUp);
        txtCaughtUpSub = findViewById(R.id.txtCaughtUpSub);
        txtNextUpcoming = findViewById(R.id.txtNextUpcoming);
        layoutHub = findViewById(R.id.layoutReviewHub);
        btnTabToday = findViewById(R.id.btnTabToday);
        btnTabOverdue = findViewById(R.id.btnTabOverdue);
        btnHubStartSession = findViewById(R.id.btnHubStartSession);

        RecyclerView rvFallback = findViewById(R.id.recyclerReviewHubFallback);
        rvFallback.setLayoutManager(new LinearLayoutManager(this));
        hubFallbackAdapter = new LedgerRowAdapter(null);
        rvFallback.setAdapter(hubFallbackAdapter);

        layoutSession = findViewById(R.id.layoutReviewSession);
        progressBar = findViewById(R.id.progressReviewSession);
        txtProgress = findViewById(R.id.txtReviewProgress);
        viewCardSubjectBand = findViewById(R.id.viewCardSubjectBand);
        txtCardSubjectLabel = findViewById(R.id.txtCardSubjectLabel);
        txtCardTitle = findViewById(R.id.txtCardTitle);
        txtCardNotes = findViewById(R.id.txtCardNotes);
        txtCardMeta = findViewById(R.id.txtCardMeta);

        rateButtons[0] = findViewById(R.id.btnRate0);
        rateButtons[1] = findViewById(R.id.btnRate1);
        rateButtons[2] = findViewById(R.id.btnRate2);
        rateButtons[3] = findViewById(R.id.btnRate3);
        rateButtons[4] = findViewById(R.id.btnRate4);
        rateButtons[5] = findViewById(R.id.btnRate5);

        for (int q = 0; q <= 5; q++) {
            final int rating = q;
            rateButtons[q].setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                submitRating(rating);
            });
        }

        layoutSummary = findViewById(R.id.layoutReviewSummary);
        txtSummaryStats = findViewById(R.id.txtSummaryStats);
        RecyclerView rvSummary = findViewById(R.id.recyclerSummaryItems);
        rvSummary.setLayoutManager(new LinearLayoutManager(this));
        summaryAdapter = new LedgerRowAdapter(null);
        rvSummary.setAdapter(summaryAdapter);

        findViewById(R.id.btnReviewErrorBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCaughtUpDone).setOnClickListener(v -> finish());
        findViewById(R.id.btnSummaryDone).setOnClickListener(v -> finish());

        btnTabToday.setOnClickListener(v -> {
            activeHubTab = MODE_TODAY;
            renderHub();
        });
        btnTabOverdue.setOnClickListener(v -> {
            activeHubTab = MODE_OVERDUE;
            renderHub();
        });
        btnHubStartSession.setOnClickListener(v -> {
            List<StudyTask> chosen = MODE_TODAY.equals(activeHubTab) ? todayTasks : overdueTasks;
            if (!chosen.isEmpty()) {
                startSession(chosen);
            }
        });

        if (MODE_SINGLE_DATE.equals(mode) && targetDate != null && targetDate.compareTo(todayStr) > 0) {
            showOnly(layoutError);
            txtErrorMsg.setText("Tasks scheduled for " + DateUtils.formatDisplayDate(targetDate) + " unlock on that day.");
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (layoutError.getVisibility() == View.VISIBLE) {
            return;
        }

        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                subjectMap.clear();
                for (Subject s : items) {
                    subjectMap.put(s.getId(), s);
                }
                if (dataLoaded) {
                    refreshView();
                }
            }

            @Override
            public void onError(String errorMessage) {
                // Non-fatal
            }
        });

        tasksReg = repo.listenAllTasks(new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                allTasks.clear();
                allTasks.addAll(items);
                ReminderPreferences.cacheTaskSchedule(ReviewActivity.this, items);

                todayTasks.clear();
                overdueTasks.clear();
                singleDateTasks.clear();

                for (StudyTask t : items) {
                    if (!t.isReviewableOn(todayStr)) continue;
                    String nr = t.getNextReview();
                    if (nr == null) continue;
                    if (nr.equals(todayStr)) {
                        todayTasks.add(t);
                    } else if (nr.compareTo(todayStr) < 0) {
                        overdueTasks.add(t);
                    }
                    if (targetDate != null && targetDate.equals(nr)) {
                        singleDateTasks.add(t);
                    }
                }

                dataLoaded = true;

                if (!inSession && !isCompleted) {
                    if (autoStartPending) {
                        autoStartPending = false;
                        List<StudyTask> autoList;
                        if (MODE_SINGLE_DATE.equals(mode)) {
                            autoList = singleDateTasks;
                        } else if (MODE_OVERDUE.equals(mode)) {
                            autoList = overdueTasks;
                        } else {
                            autoList = todayTasks;
                        }
                        if (!autoList.isEmpty()) {
                            startSession(autoList);
                            return;
                        }
                    }
                    refreshView();
                }
            }

            @Override
            public void onError(String errorMessage) {
                Toast.makeText(ReviewActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (subjectsReg != null) { subjectsReg.remove(); subjectsReg = null; }
        if (tasksReg != null) { tasksReg.remove(); tasksReg = null; }
    }

    private void showOnly(View target) {
        txtLoading.setVisibility(target == txtLoading ? View.VISIBLE : View.GONE);
        layoutError.setVisibility(target == layoutError ? View.VISIBLE : View.GONE);
        layoutAllCaughtUp.setVisibility(target == layoutAllCaughtUp ? View.VISIBLE : View.GONE);
        layoutHub.setVisibility(target == layoutHub ? View.VISIBLE : View.GONE);
        layoutSession.setVisibility(target == layoutSession ? View.VISIBLE : View.GONE);
        layoutSummary.setVisibility(target == layoutSummary ? View.VISIBLE : View.GONE);

        boolean showProgress = (target == layoutSession);
        progressBar.setVisibility(showProgress ? View.VISIBLE : View.INVISIBLE);
        if (!showProgress) {
            txtProgress.setText("");
        }
    }

    private void refreshView() {
        if (isCompleted) {
            renderSummary();
            return;
        }
        if (inSession) {
            renderCurrentCard();
            return;
        }
        if (todayTasks.isEmpty() && overdueTasks.isEmpty()) {
            showOnly(layoutAllCaughtUp);
            txtCaughtUpSub.setText("Every scheduled review for " + DateUtils.formatDisplayDate(todayStr) + " is complete.");
            renderNextUpcomingHint();
            return;
        }
        if (MODE_TODAY.equals(activeHubTab) && todayTasks.isEmpty() && !overdueTasks.isEmpty()) {
            activeHubTab = MODE_OVERDUE;
        } else if (MODE_OVERDUE.equals(activeHubTab) && overdueTasks.isEmpty() && !todayTasks.isEmpty()) {
            activeHubTab = MODE_TODAY;
        }
        renderHub();
    }

    private void renderNextUpcomingHint() {
        StreakCalculator.NextUpcoming next = StreakCalculator.findNextUpcoming(allTasks, todayStr);
        if (next == null) {
            txtNextUpcoming.setVisibility(View.GONE);
            return;
        }
        String tomorrow = DateUtils.tomorrowStr(todayStr);
        String dateLabel = tomorrow.equals(next.date)
                ? "TOMORROW"
                : DateUtils.formatDisplayDate(next.date).toUpperCase(Locale.US);
        txtNextUpcoming.setText("NEXT SCHEDULED · " + dateLabel + " (" + next.count
                + (next.count == 1 ? " TASK)" : " TASKS)"));
        txtNextUpcoming.setVisibility(View.VISIBLE);
    }

    private void renderHub() {
        showOnly(layoutHub);
        btnTabToday.setText("Today (" + todayTasks.size() + ")");
        btnTabOverdue.setText("Overdue (" + overdueTasks.size() + ")");

        boolean isTodayTab = MODE_TODAY.equals(activeHubTab);
        btnTabToday.setAlpha(isTodayTab ? 1.0f : 0.55f);
        btnTabOverdue.setAlpha(isTodayTab ? 0.55f : 1.0f);

        List<StudyTask> activeList = isTodayTab ? todayTasks : overdueTasks;
        btnHubStartSession.setEnabled(!activeList.isEmpty());
        btnHubStartSession.setText("Start Session (" + activeList.size()
                + (activeList.size() == 1 ? " Card)" : " Cards)"));

        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (StudyTask task : activeList) {
            Subject sub = subjectMap.get(task.getSubjectId());
            String meta = String.format(Locale.US, "%dd · EF %.2f · %dr",
                    task.getIntervalDays(), task.getEaseFactor(), task.getRepetitions());
            rows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "SUBJECT",
                    sub != null ? sub.getColor() : "#1B4332",
                    isTodayTab ? "DUE" : "LATE · " + task.getNextReview(),
                    isTodayTab ? R.color.ar_primary : R.color.ar_accent,
                    task.getTitle(),
                    null,
                    meta,
                    null
            ));
        }
        hubFallbackAdapter.submitList(rows);
    }

    private void startSession(List<StudyTask> tasks) {
        sessionQueue.clear();
        sessionQueue.addAll(tasks);
        sessionHistory.clear();
        currentIndex = 0;
        inSession = true;
        isCompleted = false;
        renderCurrentCard();
    }

    private void renderCurrentCard() {
        if (currentIndex >= sessionQueue.size()) {
            inSession = false;
            isCompleted = true;
            renderSummary();
            return;
        }

        showOnly(layoutSession);
        StudyTask task = sessionQueue.get(currentIndex);
        int total = sessionQueue.size();
        int step = currentIndex + 1;

        progressBar.setProgress((step * 100) / total);
        txtProgress.setText(String.format(Locale.US, "%02d / %02d", step, total));

        Subject sub = subjectMap.get(task.getSubjectId());
        String subTitle = sub != null ? sub.getTitle() : "SUBJECT";
        String subColor = sub != null ? sub.getColor() : "#1B4332";
        ColorUtils.styleTopBand(viewCardSubjectBand, subColor);
        txtCardSubjectLabel.setText(subTitle);

        txtCardTitle.setText(task.getTitle());
        if (task.getNotes() != null && !task.getNotes().trim().isEmpty()) {
            txtCardNotes.setVisibility(View.VISIBLE);
            txtCardNotes.setText(task.getNotes());
        } else {
            txtCardNotes.setVisibility(View.GONE);
        }

        txtCardMeta.setText(String.format(Locale.US, "INTERVAL %dd · EF %.2f · %d REPS · DUE %s",
                task.getIntervalDays(), task.getEaseFactor(), task.getRepetitions(), task.getNextReview()));

        for (int q = 0; q <= 5; q++) {
            Sm2Algorithm.Result preview = Sm2Algorithm.calculate(
                    q,
                    task.getEaseFactor(),
                    task.getRepetitions(),
                    task.getIntervalDays(),
                    todayStr
            );
            rateButtons[q].setText(q + " " + Sm2Algorithm.qualityLabel(q) + "\n" + preview.intervalDays + "d");
        }

        setRateButtonsEnabled(!submitting);
    }

    private void setRateButtonsEnabled(boolean enabled) {
        for (Button b : rateButtons) {
            b.setEnabled(enabled);
        }
    }

    private void submitRating(int quality) {
        if (submitting || currentIndex >= sessionQueue.size()) return;
        submitting = true;
        setRateButtonsEnabled(false);

        StudyTask currentTask = sessionQueue.get(currentIndex);
        repo.submitReview(currentTask, quality, new FirestoreRepository.Callback<Sm2Algorithm.Result>() {
            @Override
            public void onSuccess(Sm2Algorithm.Result result) {
                submitting = false;
                sessionHistory.add(new HistoryItem(currentTask, quality, result));
                currentIndex++;
                renderCurrentCard();
            }

            @Override
            public void onError(String errorMessage) {
                submitting = false;
                setRateButtonsEnabled(true);
                Toast.makeText(ReviewActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void renderSummary() {
        showOnly(layoutSummary);
        int total = sessionHistory.size();
        int correct = 0;
        int sumQ = 0;
        for (HistoryItem h : sessionHistory) {
            if (h.quality >= 3) correct++;
            sumQ += h.quality;
        }
        int accuracyPct = total > 0 ? Math.round((correct * 100f) / total) : 0;
        double avgQ = total > 0 ? (sumQ * 1.0 / total) : 0.0;

        txtSummaryStats.setText(String.format(Locale.US,
                "%d REVIEWED · %d%% RECALL (Q≥3) · AVG %.1f/5",
                total, accuracyPct, avgQ));

        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (HistoryItem h : sessionHistory) {
            Subject sub = subjectMap.get(h.task.getSubjectId());
            String meta = String.format(Locale.US, "Next %s (%dd) · EF %.2f",
                    h.result.nextReview, h.result.intervalDays, h.result.easeFactor);
            rows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "SUBJECT",
                    sub != null ? sub.getColor() : "#1B4332",
                    "Q" + h.quality + " · " + Sm2Algorithm.qualityLabel(h.quality).toUpperCase(Locale.US),
                    h.quality >= 3 ? R.color.ar_success : R.color.ar_accent,
                    h.task.getTitle(),
                    null,
                    meta,
                    null
            ));
        }
        summaryAdapter.submitList(rows);
    }
}
