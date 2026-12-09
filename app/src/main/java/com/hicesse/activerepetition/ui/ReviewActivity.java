package com.hicesse.activerepetition.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.Sm2Algorithm;
import com.hicesse.activerepetition.domain.StatsCalculator;
import com.hicesse.activerepetition.domain.StreakCalculator;
import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;
import com.hicesse.activerepetition.notification.ReminderPreferences;
import com.hicesse.activerepetition.update.AppUpdateChecker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The Card Catalog — Active Recall Desk.
 * Stacked physical index cards with tap-to-reveal notes, stage pips, optional SM-2 info drawer,
 * segmented tick progress bar, and unified segmented 0–5 rating dock.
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
    private final AppUpdateChecker appUpdateChecker = new AppUpdateChecker();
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
    private SegmentedTickBarView tickBar;
    private TextView txtProgress;
    private View viewDeckBack1;
    private View viewDeckBack2;
    private View cardActiveFront;
    private View viewCardSubjectBand;
    private TextView txtCardSubjectLabel;
    private final View[] stagePips = new View[5];
    private ImageButton btnCardInfo;
    private ScrollView scrollCardBody;
    private TextView txtCardTitle;
    private View layoutRevealedContent;
    private TextView txtCardNotes;
    private TextView txtCardNoNotes;
    private TextView txtTapToReveal;
    private TextView txtCardMeta;
    private TextView txtRatingHint;
    private View layoutSegmentedScale;
    private final TextView[] rateButtons = new TextView[6];

    private LinearLayout layoutSummary;
    private TextView txtSummaryStats;
    private TextView txtSummaryStreak;
    private TextView txtSummaryNextDue;
    private RatingDistributionBarView viewSummaryRatingDist;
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
    private boolean cardRevealed = false;
    private boolean infoExpanded = false;

    private final List<StudyTask> sessionQueue = new ArrayList<>();
    private final List<HistoryItem> sessionHistory = new ArrayList<>();
    private int currentIndex = 0;

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_review);
        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arSurfaceSecondary);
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
        hubFallbackAdapter.setFlushHorizontal(true);
        rvFallback.setAdapter(hubFallbackAdapter);

        layoutSession = findViewById(R.id.layoutReviewSession);
        tickBar = findViewById(R.id.tickBarReviewSession);
        txtProgress = findViewById(R.id.txtReviewProgress);
        viewDeckBack1 = findViewById(R.id.viewDeckBack1);
        viewDeckBack2 = findViewById(R.id.viewDeckBack2);
        cardActiveFront = findViewById(R.id.cardActiveFront);
        viewCardSubjectBand = findViewById(R.id.viewCardSubjectBand);
        txtCardSubjectLabel = findViewById(R.id.txtCardSubjectLabel);
        stagePips[0] = findViewById(R.id.pipStage1);
        stagePips[1] = findViewById(R.id.pipStage2);
        stagePips[2] = findViewById(R.id.pipStage3);
        stagePips[3] = findViewById(R.id.pipStage4);
        stagePips[4] = findViewById(R.id.pipStage5);
        btnCardInfo = findViewById(R.id.btnCardInfo);
        scrollCardBody = findViewById(R.id.scrollCardBody);
        txtCardTitle = findViewById(R.id.txtCardTitle);
        layoutRevealedContent = findViewById(R.id.layoutRevealedContent);
        txtCardNotes = findViewById(R.id.txtCardNotes);
        txtCardNoNotes = findViewById(R.id.txtCardNoNotes);
        txtTapToReveal = findViewById(R.id.txtTapToReveal);
        txtCardMeta = findViewById(R.id.txtCardMeta);
        txtRatingHint = findViewById(R.id.txtRatingHint);
        layoutSegmentedScale = findViewById(R.id.layoutSegmentedScale);

        // Clip rounded outlines cleanly for the physical card and unified 0–5 segmented dock
        cardActiveFront.setClipToOutline(true);
        layoutSegmentedScale.setClipToOutline(true);

        View.OnClickListener revealTrigger = v -> {
            if (!cardRevealed && inSession && !submitting) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                revealCurrentCard();
            }
        };
        cardActiveFront.setOnClickListener(revealTrigger);
        findViewById(R.id.layoutCardBodyTapTarget).setOnClickListener(revealTrigger);
        txtTapToReveal.setOnClickListener(revealTrigger);
        txtRatingHint.setOnClickListener(revealTrigger);

        btnCardInfo.setOnClickListener(v -> {
            infoExpanded = !infoExpanded;
            txtCardMeta.setVisibility(infoExpanded ? View.VISIBLE : View.GONE);
            btnCardInfo.setAlpha(infoExpanded ? 1.0f : 0.65f);
        });

        rateButtons[0] = findViewById(R.id.btnRate0);
        rateButtons[1] = findViewById(R.id.btnRate1);
        rateButtons[2] = findViewById(R.id.btnRate2);
        rateButtons[3] = findViewById(R.id.btnRate3);
        rateButtons[4] = findViewById(R.id.btnRate4);
        rateButtons[5] = findViewById(R.id.btnRate5);

        for (int q = 0; q <= 5; q++) {
            final int rating = q;
            rateButtons[q].setOnClickListener(v -> {
                if (!cardRevealed) {
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    revealCurrentCard();
                    return;
                }
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                submitRating(rating);
            });
        }

        layoutSummary = findViewById(R.id.layoutReviewSummary);
        txtSummaryStats = findViewById(R.id.txtSummaryStats);
        txtSummaryStreak = findViewById(R.id.txtSummaryStreak);
        txtSummaryNextDue = findViewById(R.id.txtSummaryNextDue);
        viewSummaryRatingDist = findViewById(R.id.viewSummaryRatingDist);
        RecyclerView rvSummary = findViewById(R.id.recyclerSummaryItems);
        rvSummary.setLayoutManager(new LinearLayoutManager(this));
        summaryAdapter = new LedgerRowAdapter(null);
        summaryAdapter.setFlushHorizontal(true);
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
            txtErrorMsg.setText(getString(
                    R.string.review_future_locked_msg,
                    HumanCopyFormatter.formatDisplayDate(this, targetDate)));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        appUpdateChecker.checkForUpdates(this);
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        appUpdateChecker.dismiss();
    }

    private boolean areAnimationsEnabled() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
            return false;
        }
        try {
            float scale = Settings.Global.getFloat(
                    getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);
            return scale > 0f;
        } catch (Exception e) {
            return true;
        }
    }

    private void showOnly(View target) {
        txtLoading.setVisibility(target == txtLoading ? View.VISIBLE : View.GONE);
        layoutError.setVisibility(target == layoutError ? View.VISIBLE : View.GONE);
        layoutAllCaughtUp.setVisibility(target == layoutAllCaughtUp ? View.VISIBLE : View.GONE);
        layoutHub.setVisibility(target == layoutHub ? View.VISIBLE : View.GONE);
        layoutSession.setVisibility(target == layoutSession ? View.VISIBLE : View.GONE);
        layoutSummary.setVisibility(target == layoutSummary ? View.VISIBLE : View.GONE);

        boolean showProgress = (target == layoutSession);
        tickBar.setVisibility(showProgress ? View.VISIBLE : View.INVISIBLE);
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
            renderCurrentCard(false);
            return;
        }
        if (todayTasks.isEmpty() && overdueTasks.isEmpty()) {
            showOnly(layoutAllCaughtUp);
            txtCaughtUpSub.setText(getString(
                    R.string.review_caught_up_filed_msg,
                    HumanCopyFormatter.formatDisplayDate(this, todayStr)));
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
        txtNextUpcoming.setText(HumanCopyFormatter.formatNextDueProse(
                this, next.date, next.count, todayStr));
        txtNextUpcoming.setVisibility(View.VISIBLE);
    }

    private void renderHub() {
        showOnly(layoutHub);
        btnTabToday.setText(getString(R.string.review_today_paren_format, todayTasks.size()));
        btnTabOverdue.setText(getString(R.string.review_overdue_paren_format, overdueTasks.size()));

        boolean isTodayTab = MODE_TODAY.equals(activeHubTab);
        btnTabToday.setAlpha(isTodayTab ? 1.0f : 0.55f);
        btnTabOverdue.setAlpha(isTodayTab ? 0.55f : 1.0f);

        List<StudyTask> activeList = isTodayTab ? todayTasks : overdueTasks;
        btnHubStartSession.setEnabled(!activeList.isEmpty());
        btnHubStartSession.setText(activeList.size() == 1
                ? getString(R.string.review_start_session_one)
                : getString(R.string.review_start_session_many, activeList.size()));

        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (StudyTask task : activeList) {
            Subject sub = subjectMap.get(task.getSubjectId());
            rows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : getString(R.string.sheet_card_subject_label),
                    sub != null ? sub.getColor() : "#C07F5A",
                    getString(isTodayTab ? R.string.card_status_due : R.string.card_status_overdue),
                    isTodayTab ? R.attr.arPrimaryText : R.attr.arAccent,
                    task.getTitle(),
                    null,
                    formatHumanTaskMeta(task),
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
        renderCurrentCard(false);
    }

    private void renderCurrentCard(boolean animateEntrance) {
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
        int remainingBehind = total - step;

        tickBar.setProgress(step, total);
        txtProgress.setText(String.format(Locale.US, "%02d / %02d", step, total));

        // Update physical peeking stack behind active card
        viewDeckBack1.setVisibility(remainingBehind >= 1 ? View.VISIBLE : View.GONE);
        viewDeckBack2.setVisibility(remainingBehind >= 2 ? View.VISIBLE : View.GONE);

        // Reset card reveal & info drawer state
        cardRevealed = false;
        infoExpanded = false;
        scrollCardBody.scrollTo(0, 0);

        Subject sub = subjectMap.get(task.getSubjectId());
        String subTitle = sub != null ? sub.getTitle() : "SUBJECT";
        String subColor = sub != null ? sub.getColor() : "#C07F5A";
        ColorUtils.styleTopBand(viewCardSubjectBand, subColor);
        txtCardSubjectLabel.setText(subTitle);

        // Render 5 stage pips driven by repetition + interval stage
        int filledPips = HumanCopyFormatter.computeStagePips(task);
        for (int i = 0; i < stagePips.length; i++) {
            stagePips[i].setBackgroundResource(
                    i < filledPips ? R.drawable.bg_pip_active : R.drawable.bg_pip_inactive);
        }
        View pipsGroup = findViewById(R.id.layoutCardPips);
        if (pipsGroup != null) {
            pipsGroup.setContentDescription(getString(R.string.copy_mastery_stage_cd, filledPips));
        }

        txtCardTitle.setText(task.getTitle());

        boolean hasNotes = task.getNotes() != null && !task.getNotes().trim().isEmpty();
        if (hasNotes) {
            txtCardNotes.setText(task.getNotes());
            txtCardNotes.setVisibility(View.VISIBLE);
            txtCardNoNotes.setVisibility(View.GONE);
            txtTapToReveal.setText(R.string.review_tap_to_reveal_notes);
        } else {
            txtCardNotes.setText("");
            txtCardNotes.setVisibility(View.GONE);
            txtCardNoNotes.setVisibility(View.VISIBLE);
            txtTapToReveal.setText(R.string.review_tap_to_reveal);
        }

        layoutRevealedContent.setVisibility(View.GONE);
        layoutRevealedContent.setAlpha(0f);
        txtTapToReveal.setVisibility(View.VISIBLE);
        txtTapToReveal.setAlpha(1f);

        txtCardMeta.setText(String.format(Locale.US, "INTERVAL %dd · EF %.2f · %d REPS · DUE %s",
                task.getIntervalDays(), task.getEaseFactor(), task.getRepetitions(), task.getNextReview()));
        txtCardMeta.setVisibility(View.GONE);
        btnCardInfo.setAlpha(0.65f);

        // Reset segmented rating dock to quiet pre-reveal state (labels hidden until reveal)
        txtRatingHint.setText(R.string.review_reveal_to_rate);
        layoutSegmentedScale.setAlpha(0.38f);
        for (int q = 0; q <= 5; q++) {
            rateButtons[q].setText("");
        }
        setRateButtonsEnabled(!submitting);

        // Reset card transforms & optionally rise cleanly from the stack
        cardActiveFront.animate().cancel();
        viewDeckBack1.animate().cancel();
        cardActiveFront.setTranslationX(0f);
        cardActiveFront.setRotation(0f);

        if (animateEntrance && areAnimationsEnabled()) {
            float d = getResources().getDisplayMetrics().density;
            cardActiveFront.setTranslationY(18f * d);
            cardActiveFront.setScaleX(0.96f);
            cardActiveFront.setScaleY(0.96f);
            cardActiveFront.setAlpha(0f);
            cardActiveFront.animate()
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(190)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            cardActiveFront.setTranslationY(0f);
            cardActiveFront.setScaleX(1f);
            cardActiveFront.setScaleY(1f);
            cardActiveFront.setAlpha(1f);
        }
    }

    private void revealCurrentCard() {
        if (cardRevealed) return;
        cardRevealed = true;

        txtTapToReveal.setVisibility(View.GONE);
        layoutRevealedContent.setVisibility(View.VISIBLE);
        txtRatingHint.setText(R.string.review_rate_your_recall);

        for (int q = 0; q <= 5; q++) {
            rateButtons[q].setText(HumanCopyFormatter.formatQualityLabel(this, q));
        }

        if (areAnimationsEnabled()) {
            // Subtle tactile flip-tilt + crisp reveal fade
            cardActiveFront.setScaleX(0.985f);
            cardActiveFront.animate()
                    .scaleX(1f)
                    .setDuration(160)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            layoutRevealedContent.setAlpha(0f);
            layoutRevealedContent.setTranslationY(8f * getResources().getDisplayMetrics().density);
            layoutRevealedContent.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(180)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            layoutSegmentedScale.animate()
                    .alpha(1.0f)
                    .setDuration(180)
                    .start();
        } else {
            layoutRevealedContent.setAlpha(1f);
            layoutRevealedContent.setTranslationY(0f);
            layoutSegmentedScale.setAlpha(1.0f);
        }
    }

    private void setRateButtonsEnabled(boolean enabled) {
        for (TextView b : rateButtons) {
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
                sessionHistory.add(new HistoryItem(currentTask, quality, result));
                advanceWithCardTransition();
            }

            @Override
            public void onError(String errorMessage) {
                submitting = false;
                setRateButtonsEnabled(true);
                Toast.makeText(ReviewActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void advanceWithCardTransition() {
        if (!areAnimationsEnabled()) {
            submitting = false;
            currentIndex++;
            renderCurrentCard(false);
            return;
        }

        float d = getResources().getDisplayMetrics().density;
        cardActiveFront.animate()
                .translationX(-110f * d)
                .rotation(-3f)
                .alpha(0f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        cardActiveFront.animate().setListener(null);
                        submitting = false;
                        currentIndex++;
                        renderCurrentCard(true);
                    }
                })
                .start();
    }

    private void renderSummary() {
        showOnly(layoutSummary);
        List<Integer> ratings = new ArrayList<>(sessionHistory.size());
        Map<String, HistoryItem> updatedById = new HashMap<>();
        for (HistoryItem h : sessionHistory) {
            ratings.add(h.quality);
            if (h.task.getId() != null) {
                updatedById.put(h.task.getId(), h);
            }
        }
        List<StudyTask> effectiveTasks = new ArrayList<>(allTasks.size());
        for (StudyTask t : allTasks) {
            StudyTask copy = t.copy();
            HistoryItem h = t.getId() != null ? updatedById.get(t.getId()) : null;
            if (h != null) {
                copy.setNextReview(h.result.nextReview);
                copy.setEaseFactor(h.result.easeFactor);
                copy.setIntervalDays(h.result.intervalDays);
                copy.setRepetitions(h.result.repetitions);
                copy.setLastReviewedDate(todayStr);
            }
            effectiveTasks.add(copy);
        }

        StatsCalculator.SessionSummary immediateSummary = StatsCalculator.computeSessionSummary(
                ratings,
                effectiveTasks,
                Collections.singletonList(todayStr),
                todayStr
        );
        applySessionSummaryUi(immediateSummary);

        String ninetyDaysAgo = DateUtils.addDays(todayStr, -90);
        repo.getReviewLogsSince(ninetyDaysAgo, false, new FirestoreRepository.Callback<List<ReviewLog>>() {
            @Override
            public void onSuccess(List<ReviewLog> logs) {
                if (isFinishing() || isDestroyed() || !isCompleted) return;
                Set<String> dates = new HashSet<>();
                for (ReviewLog l : logs) {
                    if (l.getReviewedDate() != null) dates.add(l.getReviewedDate());
                }
                StatsCalculator.SessionSummary refined = StatsCalculator.computeSessionSummary(
                        ratings, effectiveTasks, dates, todayStr);
                applySessionSummaryUi(refined);
            }

            @Override
            public void onError(String errorMessage) {
                // Keep immediate streak >= 1 already displayed
            }
        });

        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (HistoryItem h : sessionHistory) {
            Subject sub = subjectMap.get(h.task.getSubjectId());
            String nextLabel = HumanCopyFormatter.formatNextIntervalHuman(this, h.result.intervalDays);
            rows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : getString(R.string.sheet_card_subject_label),
                    sub != null ? sub.getColor() : "#C07F5A",
                    HumanCopyFormatter.formatQualityLabel(this, h.quality),
                    h.quality >= 3 ? R.attr.arCompletedFg : R.attr.arAccent,
                    h.task.getTitle(),
                    null,
                    nextLabel,
                    null,
                    h.quality >= 3
            ));
        }
        summaryAdapter.submitList(rows);
    }

    private void applySessionSummaryUi(@NonNull StatsCalculator.SessionSummary summary) {
        txtSummaryStats.setText(summary.cardsReviewed == 1
                ? getString(R.string.review_summary_stats_one, summary.accuracyPercent)
                : getString(R.string.review_summary_stats_many,
                        summary.cardsReviewed, summary.accuracyPercent));
        txtSummaryStreak.setText(getString(R.string.stats_summary_streak_value, summary.streakDays));
        if (summary.nextDueDate != null) {
            txtSummaryNextDue.setText(HumanCopyFormatter.formatNextDueProse(
                    this, summary.nextDueDate, summary.nextDueCount, todayStr));
        } else {
            txtSummaryNextDue.setText(R.string.stats_summary_next_due_none);
        }
        viewSummaryRatingDist.setRatingCounts(summary.ratingCounts);
    }

    private String formatHumanTaskMeta(StudyTask task) {
        return HumanCopyFormatter.formatTaskMeta(this, task);
    }
}
