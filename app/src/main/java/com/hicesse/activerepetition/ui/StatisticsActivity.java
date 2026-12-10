package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.StatsCalculator;
import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.List;

/**
 * Study Statistics dashboard: totals, 30-day retention, 7-day due forecast,
 * 12-week review heatmap, and per-subject SM-2 stage distribution.
 * Uses bounded review_log queries cached in memory per session.
 */
public class StatisticsActivity extends AppCompatActivity {

    private FirestoreRepository repo;
    private String todayStr;

    private View layoutLoading;
    private View layoutStatusBanner;
    private TextView txtStatusTitle;
    private TextView txtStatusMessage;
    private View scrollEmpty;
    private View scrollContent;

    private TextView txtTotalCards;
    private TextView txtTotalSubjects;
    private TextView txtReviews30d;
    private TextView txtRetention30d;
    private TextView txtStreak;
    private TextView txtStarred;
    private TextView txtMasteryPct;
    private StageDistributionBarView viewGlobalStages;
    private TextView txtGlobalStageCounts;
    private DueForecastBarChartView viewDueForecast;
    private ReviewHeatmapView viewHeatmap;
    private TextView txtHeatmapSummary;
    private TextView txtSubjectsLabel;
    private LinearLayout containerSubjectStats;

    private final List<Subject> subjects = new ArrayList<>();
    private final List<StudyTask> tasks = new ArrayList<>();
    private final List<ReviewLog> recentLogs = new ArrayList<>();

    private boolean hasLoadedTasks = false;
    private boolean hasLoadedLogs = false;
    @Nullable private String logsErrorMessage = null;

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_statistics);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootStatistics));
        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arBg);

        repo = new FirestoreRepository();
        if (repo.getCurrentUid() == null) {
            finish();
            return;
        }
        todayStr = DateUtils.todayStr();

        View btnRefresh = findViewById(R.id.btnStatsRefresh);
        View btnRetry = findViewById(R.id.btnStatsRetry);
        findViewById(R.id.btnStatsBack).setOnClickListener(v -> finish());
        if (btnRefresh != null) {
            btnRefresh.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
                loadLogs(true);
            });
        }
        if (btnRetry != null) {
            btnRetry.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
                loadLogs(true);
            });
        }
        TactileFeedback.attachPressSpring(btnRefresh, btnRetry);

        layoutLoading = findViewById(R.id.layoutStatsLoading);
        layoutStatusBanner = findViewById(R.id.layoutStatsStatusBanner);
        txtStatusTitle = findViewById(R.id.txtStatsStatusTitle);
        txtStatusMessage = findViewById(R.id.txtStatsStatusMessage);
        scrollEmpty = findViewById(R.id.scrollStatsEmpty);
        scrollContent = findViewById(R.id.scrollStatsContent);

        txtTotalCards = findViewById(R.id.txtStatTotalCards);
        txtTotalSubjects = findViewById(R.id.txtStatTotalSubjects);
        txtReviews30d = findViewById(R.id.txtStatReviews30d);
        txtRetention30d = findViewById(R.id.txtStatRetention30d);
        txtStreak = findViewById(R.id.txtStatStreak);
        txtStarred = findViewById(R.id.txtStatStarred);
        txtMasteryPct = findViewById(R.id.txtStatsMasteryPct);
        viewGlobalStages = findViewById(R.id.viewStatsGlobalStages);
        txtGlobalStageCounts = findViewById(R.id.txtStatsGlobalStageCounts);
        viewDueForecast = findViewById(R.id.viewStatsDueForecast);
        viewHeatmap = findViewById(R.id.viewStatsHeatmap);
        txtHeatmapSummary = findViewById(R.id.txtStatsHeatmapSummary);
        txtSubjectsLabel = findViewById(R.id.txtStatsSubjectsLabel);
        containerSubjectStats = findViewById(R.id.containerSubjectStats);
    }

    @Override
    protected void onStart() {
        super.onStart();
        todayStr = DateUtils.todayStr();
        attachListeners();
        loadLogs(false);
        render();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (subjectsReg != null) { subjectsReg.remove(); subjectsReg = null; }
        if (tasksReg != null) { tasksReg.remove(); tasksReg = null; }
    }

    private void attachListeners() {
        if (subjectsReg != null) subjectsReg.remove();
        if (tasksReg != null) tasksReg.remove();

        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                subjects.clear();
                subjects.addAll(items);
                render();
            }

            @Override
            public void onError(String errorMessage) {
                // Non-fatal
            }
        });

        tasksReg = repo.listenAllTasks(new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                hasLoadedTasks = true;
                tasks.clear();
                tasks.addAll(items);
                render();
            }

            @Override
            public void onError(String errorMessage) {
                hasLoadedTasks = true;
                render();
            }
        });
    }

    private void loadLogs(boolean forceRefresh) {
        logsErrorMessage = null;
        String startDate = StatsCalculator.computeHeatmapStartDate(todayStr);
        repo.getReviewLogsSince(startDate, forceRefresh, new FirestoreRepository.Callback<List<ReviewLog>>() {
            @Override
            public void onSuccess(List<ReviewLog> data) {
                if (isFinishing() || isDestroyed()) return;
                hasLoadedLogs = true;
                logsErrorMessage = null;
                recentLogs.clear();
                recentLogs.addAll(data);
                render();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                hasLoadedLogs = true;
                logsErrorMessage = errorMessage;
                render();
            }
        });
    }

    private void render() {
        boolean offline = isDeviceOffline(this);
        if (!hasLoadedTasks && !hasLoadedLogs) {
            layoutLoading.setVisibility(View.VISIBLE);
            layoutStatusBanner.setVisibility(View.GONE);
            scrollEmpty.setVisibility(View.GONE);
            scrollContent.setVisibility(View.GONE);
            return;
        }
        layoutLoading.setVisibility(View.GONE);

        if (logsErrorMessage != null) {
            layoutStatusBanner.setVisibility(View.VISIBLE);
            txtStatusTitle.setText(R.string.stats_error_title);
            txtStatusMessage.setText(offline ? getString(R.string.stats_offline_body) : logsErrorMessage);
        } else if (offline) {
            layoutStatusBanner.setVisibility(View.VISIBLE);
            txtStatusTitle.setText(R.string.stats_offline_title);
            txtStatusMessage.setText(R.string.stats_offline_body);
        } else {
            layoutStatusBanner.setVisibility(View.GONE);
        }

        if (tasks.isEmpty() && recentLogs.isEmpty() && subjects.isEmpty()) {
            scrollEmpty.setVisibility(View.VISIBLE);
            scrollContent.setVisibility(View.GONE);
            return;
        }

        scrollEmpty.setVisibility(View.GONE);
        scrollContent.setVisibility(View.VISIBLE);

        StatsCalculator.OverviewStats stats = StatsCalculator.computeOverviewStats(
                subjects, tasks, recentLogs, todayStr);

        txtTotalCards.setText(String.valueOf(stats.totalCards));
        txtTotalSubjects.setText(String.valueOf(stats.totalSubjects));
        txtReviews30d.setText(String.valueOf(stats.reviews30d));
        txtRetention30d.setText(stats.hasReviews30d
                ? getString(R.string.stats_percent_format, stats.retention30dPercent)
                : getString(R.string.stats_retention_empty));
        txtStreak.setText(stats.currentStreakDays == 1
                ? getString(R.string.stats_streak_one_day_value)
                : getString(R.string.stats_streak_days_value, stats.currentStreakDays));
        txtStarred.setText(String.valueOf(stats.starredCards));

        txtMasteryPct.setText(getString(R.string.stats_mastery_pct_format, stats.masteryPercent));
        viewGlobalStages.setDistribution(
                stats.newCount, stats.learningCount, stats.maturingCount, stats.masteredCount);
        txtGlobalStageCounts.setText(getString(
                R.string.stats_stage_legend_format,
                stats.newCount, stats.learningCount, stats.maturingCount, stats.masteredCount));

        viewDueForecast.setForecast(stats.forecastDates, stats.forecastCounts);

        viewHeatmap.setHeatmapData(stats.heatmapDays, stats.heatmapActiveDays, stats.heatmapTotalReviews);
        txtHeatmapSummary.setText(getString(
                R.string.stats_heatmap_summary_format,
                stats.heatmapActiveDays, stats.heatmapTotalReviews));

        containerSubjectStats.removeAllViews();
        if (stats.subjectBreakdowns.isEmpty()) {
            txtSubjectsLabel.setVisibility(View.GONE);
        } else {
            txtSubjectsLabel.setVisibility(View.VISIBLE);
            LayoutInflater inflater = LayoutInflater.from(this);
            for (StatsCalculator.SubjectStageBreakdown sub : stats.subjectBreakdowns) {
                View row = inflater.inflate(R.layout.item_subject_stat_row, containerSubjectStats, false);
                View bar = row.findViewById(R.id.viewSubjectStatBar);
                TextView title = row.findViewById(R.id.txtSubjectStatTitle);
                TextView meta = row.findViewById(R.id.txtSubjectStatMeta);
                StageDistributionBarView stages = row.findViewById(R.id.viewSubjectStatStages);
                TextView counts = row.findViewById(R.id.txtSubjectStatCounts);

                ColorUtils.styleSubjectBar(bar, sub.subjectColor);
                title.setText(sub.subjectTitle);
                String cardLabel = sub.totalCards == 1
                        ? getString(R.string.stats_subject_one_card)
                        : getString(R.string.stats_subject_cards_count, sub.totalCards);
                String pctLabel = getString(R.string.stats_mastery_pct_format, sub.masteryPercent);
                meta.setText(getString(R.string.stats_subject_meta_format, cardLabel, pctLabel));
                stages.setDistribution(sub.newCount, sub.learningCount, sub.maturingCount, sub.masteredCount);
                counts.setText(getString(
                        R.string.stats_stage_legend_format,
                        sub.newCount, sub.learningCount, sub.maturingCount, sub.masteredCount));
                containerSubjectStats.addView(row);
            }
        }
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
}
