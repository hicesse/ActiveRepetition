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
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.Sm2Algorithm;
import com.hicesse.activerepetition.domain.StreakCalculator;
import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The Card Catalog Home screen: two-block hero (due count + daily progress arc + streak ember),
 * warm stationery week strip, due items first, collapsible "Done today (N)" drawer,
 * first-run empty-box guidance, and offline/sync status feedback.
 */
public class HomeFragment extends Fragment implements MainActivity.TabRefreshable {

    private static final int HERO_ACTION_REVIEW = 0;
    private static final int HERO_ACTION_CREATE_SUBJECT = 1;
    private static final int HERO_ACTION_ADD_CARD = 2;

    private TextView txtTodayDate;
    private TextView txtGreetingLine;
    private View layoutStreakBadge;
    private TextView txtStreakCount;
    private TextView txtStreakSuffix;

    private View layoutLoading;
    private View layoutStatusBanner;
    private ImageView imgStatusIcon;
    private TextView txtStatusTitle;
    private TextView txtStatusMessage;
    private MaterialButton btnStatusRetry;

    private View cardHero;
    private View layoutWeekStrip;
    private View layoutAgendaSection;
    private TextView txtDueBigNumber;
    private ImageView imgHeroCaughtUpGlyph;
    private TextView txtDueHeadline;
    private TextView txtOverdueSubline;
    private DailyProgressArcView progressArcView;
    private MaterialButton btnHeroStartReview;
    private LinearLayout containerWeekStrip;
    private TextView txtAgendaTitle;
    private TextView txtAgendaEmpty;
    private LedgerRowAdapter dueAdapter;

    private View layoutDoneSection;
    private View layoutDoneToggle;
    private TextView txtDoneToggleLabel;
    private ImageView imgDoneChevron;
    private RecyclerView recyclerDone;
    private LedgerRowAdapter doneAdapter;

    private String todayStr;
    private String selectedDate;
    private String primaryCtaMode = ReviewActivity.MODE_TODAY;
    private int heroAction = HERO_ACTION_REVIEW;
    private boolean doneExpanded = false;

    // Sync state hooks (populated via updateSyncState() once MainActivity exposes initial-load & error hooks)
    private boolean hostDataLoaded = true;
    @Nullable
    private String hostSyncError = null;
    @Nullable
    private String logsSyncError = null;

    private final List<ReviewLog> todayLogs = new ArrayList<>();
    private final List<ReviewLog> selectedDayLogs = new ArrayList<>();
    private ListenerRegistration todayLogsReg;
    private ListenerRegistration selectedDayLogsReg;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        todayStr = DateUtils.todayStr();
        if (selectedDate == null) {
            selectedDate = todayStr;
        }

        txtTodayDate = view.findViewById(R.id.txtTodayDate);
        txtGreetingLine = view.findViewById(R.id.txtGreetingLine);
        layoutStreakBadge = view.findViewById(R.id.layoutStreakBadge);
        txtStreakCount = view.findViewById(R.id.txtStreakCount);
        txtStreakSuffix = view.findViewById(R.id.txtStreakSuffix);

        layoutLoading = view.findViewById(R.id.layoutHomeLoading);
        layoutStatusBanner = view.findViewById(R.id.layoutHomeStatusBanner);
        imgStatusIcon = view.findViewById(R.id.imgHomeStatusIcon);
        txtStatusTitle = view.findViewById(R.id.txtHomeStatusTitle);
        txtStatusMessage = view.findViewById(R.id.txtHomeStatusMessage);
        btnStatusRetry = view.findViewById(R.id.btnHomeStatusRetry);

        cardHero = view.findViewById(R.id.cardHomeHero);
        layoutWeekStrip = view.findViewById(R.id.layoutHomeWeekStrip);
        layoutAgendaSection = view.findViewById(R.id.layoutHomeAgendaSection);
        txtDueBigNumber = view.findViewById(R.id.txtDueBigNumber);
        imgHeroCaughtUpGlyph = view.findViewById(R.id.imgHeroCaughtUpGlyph);
        txtDueHeadline = view.findViewById(R.id.txtDueHeadline);
        txtOverdueSubline = view.findViewById(R.id.txtOverdueSubline);
        progressArcView = view.findViewById(R.id.viewDailyProgressArc);
        btnHeroStartReview = view.findViewById(R.id.btnHeroStartReview);
        containerWeekStrip = view.findViewById(R.id.containerWeekStrip);
        txtAgendaTitle = view.findViewById(R.id.txtAgendaTitle);
        txtAgendaEmpty = view.findViewById(R.id.txtHomeAgendaEmpty);

        RecyclerView rvDue = view.findViewById(R.id.recyclerHomeDue);
        rvDue.setLayoutManager(new LinearLayoutManager(requireContext()));
        dueAdapter = new LedgerRowAdapter(null);
        dueAdapter.setFlushHorizontal(true);
        rvDue.setAdapter(dueAdapter);

        layoutDoneSection = view.findViewById(R.id.layoutHomeDoneSection);
        layoutDoneToggle = view.findViewById(R.id.layoutHomeDoneToggle);
        layoutDoneToggle.setClipToOutline(true);
        txtDoneToggleLabel = view.findViewById(R.id.txtHomeDoneToggleLabel);
        imgDoneChevron = view.findViewById(R.id.imgHomeDoneChevron);
        recyclerDone = view.findViewById(R.id.recyclerHomeDone);
        recyclerDone.setLayoutManager(new LinearLayoutManager(requireContext()));
        doneAdapter = new LedgerRowAdapter(null);
        doneAdapter.setFlushHorizontal(true);
        recyclerDone.setAdapter(doneAdapter);

        layoutDoneToggle.setOnClickListener(v -> {
            doneExpanded = !doneExpanded;
            applyDoneDrawerState();
        });

        btnStatusRetry.setOnClickListener(v -> handleRetry());

        btnHeroStartReview.setOnClickListener(v -> {
            MainActivity host = host();
            if (host == null) return;
            if (heroAction == HERO_ACTION_CREATE_SUBJECT) {
                SubjectDialogHelper.showSubjectDialog(requireContext(), host.getRepo(), null);
            } else if (heroAction == HERO_ACTION_ADD_CARD) {
                TaskDialogHelper.showTaskDialog(
                        requireContext(), host.getRepo(), host.getSubjects(), null, null, todayStr);
            } else {
                Intent intent = new Intent(requireContext(), ReviewActivity.class);
                intent.putExtra(ReviewActivity.EXTRA_MODE, primaryCtaMode);
                intent.putExtra(ReviewActivity.EXTRA_AUTO_START, true);
                startActivity(intent);
            }
        });

        view.findViewById(R.id.btnOpenFullCalendar).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), CalendarActivity.class);
            MainActivity host = host();
            if (host != null) {
                intent.putStringArrayListExtra(
                        CalendarActivity.EXTRA_REVIEWED_DATES,
                        new ArrayList<>(host.getAllReviewDates()));
            }
            startActivity(intent);
        });

        view.findViewById(R.id.btnAgendaAddTask).setOnClickListener(v -> {
            MainActivity host = host();
            if (host == null) return;
            if (host.getSubjects().isEmpty()) {
                SubjectDialogHelper.showSubjectDialog(requireContext(), host.getRepo(), null);
            } else {
                TaskDialogHelper.showTaskDialog(
                        requireContext(), host.getRepo(), host.getSubjects(), null, null, selectedDate);
            }
        });

        MainActivity host = host();
        if (host != null) {
            hostDataLoaded = host.isInitialSyncComplete();
            hostSyncError = host.getLastSyncError();
        }
        onDataUpdated();
    }

    @Override
    public void onStart() {
        super.onStart();
        todayStr = DateUtils.todayStr();
        attachTodayLogsListener();
        attachSelectedDayLogsListener();
        onDataUpdated();
    }

    @Override
    public void onResume() {
        super.onResume();
        onDataUpdated();
    }

    @Override
    public void onStop() {
        super.onStop();
        if (todayLogsReg != null) {
            todayLogsReg.remove();
            todayLogsReg = null;
        }
        if (selectedDayLogsReg != null) {
            selectedDayLogsReg.remove();
            selectedDayLogsReg = null;
        }
    }

    /**
     * Hook for MainActivity (Step 3 integration) to push initial-load & sync-error state
     * into this fragment without tight coupling.
     */
    public void updateSyncState(boolean initialDataLoaded, @Nullable String syncError) {
        this.hostDataLoaded = initialDataLoaded;
        this.hostSyncError = syncError;
        if (isAdded() && getView() != null) {
            onDataUpdated();
        }
    }

    private void handleRetry() {
        if (!isAdded()) return;
        if (isDeviceOffline(requireContext())) {
            TaskDialogHelper.showStyledFeedback(
                    requireContext(), "Still offline. Check your connection and try again.");
            onDataUpdated();
            return;
        }
        logsSyncError = null;
        hostSyncError = null;
        attachTodayLogsListener();
        attachSelectedDayLogsListener();
        MainActivity host = host();
        if (host != null) {
            host.retrySync();
        } else {
            onDataUpdated();
        }
    }

    @Nullable
    private MainActivity host() {
        return getActivity() instanceof MainActivity ? (MainActivity) getActivity() : null;
    }

    private void attachTodayLogsListener() {
        MainActivity host = host();
        if (host == null) return;
        if (todayLogsReg != null) {
            todayLogsReg.remove();
            todayLogsReg = null;
        }
        todayLogs.clear();
        todayLogsReg = host.getRepo().listenReviewLogsForDate(todayStr,
                new FirestoreRepository.ListListener<ReviewLog>() {
                    @Override
                    public void onUpdate(List<ReviewLog> items) {
                        logsSyncError = null;
                        todayLogs.clear();
                        todayLogs.addAll(items);
                        if (todayStr.equals(selectedDate)) {
                            selectedDayLogs.clear();
                            selectedDayLogs.addAll(items);
                        }
                        if (isAdded()) {
                            onDataUpdated();
                        }
                    }

                    @Override
                    public void onError(String errorMessage) {
                        logsSyncError = errorMessage;
                        if (isAdded()) {
                            onDataUpdated();
                        }
                    }
                });
    }

    private void attachSelectedDayLogsListener() {
        MainActivity host = host();
        if (host == null) return;
        if (selectedDayLogsReg != null) {
            selectedDayLogsReg.remove();
            selectedDayLogsReg = null;
        }
        selectedDayLogs.clear();
        if (todayStr.equals(selectedDate)) {
            selectedDayLogs.addAll(todayLogs);
            if (isAdded()) renderAgenda();
            return;
        }
        selectedDayLogsReg = host.getRepo().listenReviewLogsForDate(selectedDate,
                new FirestoreRepository.ListListener<ReviewLog>() {
                    @Override
                    public void onUpdate(List<ReviewLog> items) {
                        selectedDayLogs.clear();
                        selectedDayLogs.addAll(items);
                        if (isAdded()) {
                            renderAgenda();
                        }
                    }

                    @Override
                    public void onError(String errorMessage) {
                        // Non-fatal for secondary day preview
                    }
                });
    }

    @Override
    public void onDataUpdated() {
        if (!isAdded() || getView() == null) return;
        MainActivity host = host();
        if (host == null) return;

        txtTodayDate.setText(DateUtils.formatDisplayDate(todayStr).toUpperCase(Locale.US));
        String name = host.getDisplayName();
        String safeName = (name != null && !name.isEmpty()) ? name : "Learner";
        txtGreetingLine.setText(DateUtils.greetingPrefix() + " " + safeName);

        int streak = StreakCalculator.calculateCurrentStreak(host.getAllReviewDates(), todayStr);
        if (streak > 0) {
            layoutStreakBadge.setVisibility(View.VISIBLE);
            txtStreakCount.setText(String.valueOf(streak));
            txtStreakSuffix.setText("day streak");
            layoutStreakBadge.setContentDescription(streak + (streak == 1 ? " day streak" : " days streak"));
        } else {
            layoutStreakBadge.setVisibility(View.GONE);
        }

        boolean offline = isDeviceOffline(requireContext());
        boolean hasAnyData = !host.getSubjects().isEmpty() || !host.getAllTasks().isEmpty();
        String activeError = hostSyncError != null ? hostSyncError : logsSyncError;

        // 1. Offline with zero cached items -> show calm offline card and hide premature empty void
        if (offline && !hasAnyData) {
            layoutLoading.setVisibility(View.GONE);
            showStatusBanner(
                    false,
                    "You're offline",
                    "Reconnect to load your card box and review schedule.",
                    "Try again");
            cardHero.setVisibility(View.GONE);
            layoutWeekStrip.setVisibility(View.GONE);
            layoutAgendaSection.setVisibility(View.GONE);
            return;
        }

        // 2. Initial loading (online, before first Firestore snapshot)
        if (!hostDataLoaded && !hasAnyData && activeError == null) {
            layoutLoading.setVisibility(View.VISIBLE);
            layoutStatusBanner.setVisibility(View.GONE);
            cardHero.setVisibility(View.GONE);
            layoutWeekStrip.setVisibility(View.GONE);
            layoutAgendaSection.setVisibility(View.GONE);
            return;
        }

        layoutLoading.setVisibility(View.GONE);

        // 3. Sync error or offline-with-cached-data banner
        if (activeError != null) {
            showStatusBanner(
                    true,
                    "Couldn't sync right now",
                    friendlySyncError(activeError, offline),
                    "Try again");
            if (!hasAnyData) {
                cardHero.setVisibility(View.GONE);
                layoutWeekStrip.setVisibility(View.GONE);
                layoutAgendaSection.setVisibility(View.GONE);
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

        cardHero.setVisibility(View.VISIBLE);
        layoutWeekStrip.setVisibility(View.VISIBLE);
        layoutAgendaSection.setVisibility(View.VISIBLE);

        renderHero();
        renderWeekStrip();
        renderAgenda();
    }

    private void showStatusBanner(boolean isError, String title, String message, String buttonLabel) {
        layoutStatusBanner.setVisibility(View.VISIBLE);
        layoutStatusBanner.setBackgroundResource(
                isError ? R.drawable.bg_error_banner : R.drawable.bg_soft_container);
        int accentTint = ContextCompat.getColor(
                requireContext(), isError ? R.color.ar_error : R.color.ar_primary_text);
        ImageViewCompat.setImageTintList(imgStatusIcon, ColorStateList.valueOf(accentTint));
        txtStatusTitle.setText(title);
        txtStatusTitle.setTextColor(ContextCompat.getColor(
                requireContext(), isError ? R.color.ar_error : R.color.ar_text_primary));
        txtStatusMessage.setText(message);
        btnStatusRetry.setText(buttonLabel);
    }

    private void renderHero() {
        MainActivity host = host();
        if (host == null || !isAdded()) return;

        List<Subject> subjects = host.getSubjects();
        List<StudyTask> allTasks = host.getAllTasks();

        // First-run state 1: Brand-new account with 0 subjects (and 0 cards)
        if (subjects.isEmpty() && allTasks.isEmpty()) {
            heroAction = HERO_ACTION_CREATE_SUBJECT;
            txtDueBigNumber.setVisibility(View.GONE);
            progressArcView.setVisibility(View.GONE);
            imgHeroCaughtUpGlyph.setVisibility(View.VISIBLE);
            imgHeroCaughtUpGlyph.setImageResource(R.drawable.ic_card_box);
            imgHeroCaughtUpGlyph.setContentDescription("Empty card box");
            txtDueHeadline.setText("Your card box is empty.");
            txtOverdueSubline.setVisibility(View.VISIBLE);
            txtOverdueSubline.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_text_secondary));
            txtOverdueSubline.setText("Create a subject divider to start filing study cards.");
            btnHeroStartReview.setVisibility(View.VISIBLE);
            btnHeroStartReview.setText("Create first subject");
            return;
        }

        // First-run state 2: Subjects exist (>0) but 0 cards have been added yet
        if (allTasks.isEmpty()) {
            heroAction = HERO_ACTION_ADD_CARD;
            txtDueBigNumber.setVisibility(View.GONE);
            progressArcView.setVisibility(View.GONE);
            imgHeroCaughtUpGlyph.setVisibility(View.VISIBLE);
            imgHeroCaughtUpGlyph.setImageResource(R.drawable.ic_card_box);
            imgHeroCaughtUpGlyph.setContentDescription("No study cards yet");
            txtDueHeadline.setText("Ready for your first card.");
            txtOverdueSubline.setVisibility(View.VISIBLE);
            txtOverdueSubline.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_text_secondary));
            txtOverdueSubline.setText("File a concept under one of your subjects to begin spaced repetition.");
            btnHeroStartReview.setVisibility(View.VISIBLE);
            btnHeroStartReview.setText("Add your first card");
            return;
        }

        int dueToday = 0;
        int overdue = 0;
        for (StudyTask t : allTasks) {
            if (!t.isReviewableOn(todayStr) || t.getNextReview() == null) continue;
            int cmp = t.getNextReview().compareTo(todayStr);
            if (cmp == 0) dueToday++;
            else if (cmp < 0) overdue++;
        }

        // Arc counts are derived in-memory from already-loaded tasks + existing daily log listener (no extra reads).
        int doneToday = todayLogs.size();
        int totalToday = doneToday + dueToday;
        if (totalToday > 0) {
            progressArcView.setVisibility(View.VISIBLE);
            progressArcView.setProgress(doneToday, totalToday);
        } else {
            progressArcView.setVisibility(View.GONE);
        }

        if (dueToday > 0) {
            heroAction = HERO_ACTION_REVIEW;
            primaryCtaMode = ReviewActivity.MODE_TODAY;
            txtDueBigNumber.setVisibility(View.VISIBLE);
            imgHeroCaughtUpGlyph.setVisibility(View.GONE);
            txtDueBigNumber.setText(String.valueOf(dueToday));
            txtDueBigNumber.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_text_primary));
            txtDueHeadline.setText(dueToday == 1 ? "card due today" : "cards due today");
            if (overdue > 0) {
                txtOverdueSubline.setVisibility(View.VISIBLE);
                txtOverdueSubline.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_accent));
                txtOverdueSubline.setText("+ " + overdue + " overdue waiting");
            } else {
                txtOverdueSubline.setVisibility(View.GONE);
            }
            btnHeroStartReview.setVisibility(View.VISIBLE);
            btnHeroStartReview.setText("Begin review");
        } else if (overdue > 0) {
            heroAction = HERO_ACTION_REVIEW;
            primaryCtaMode = ReviewActivity.MODE_OVERDUE;
            txtDueBigNumber.setVisibility(View.VISIBLE);
            imgHeroCaughtUpGlyph.setVisibility(View.GONE);
            txtDueBigNumber.setText(String.valueOf(overdue));
            txtDueBigNumber.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_accent));
            txtDueHeadline.setText(overdue == 1 ? "overdue card waiting" : "overdue cards waiting");
            txtOverdueSubline.setVisibility(View.GONE);
            btnHeroStartReview.setVisibility(View.VISIBLE);
            btnHeroStartReview.setText("Catch up overdue");
        } else {
            heroAction = HERO_ACTION_REVIEW;
            txtDueBigNumber.setVisibility(View.GONE);
            imgHeroCaughtUpGlyph.setVisibility(View.VISIBLE);
            imgHeroCaughtUpGlyph.setImageResource(R.drawable.ic_caught_up);
            imgHeroCaughtUpGlyph.setContentDescription("All caught up");
            txtDueHeadline.setText("All caught up.");
            if (doneToday > 0) {
                txtOverdueSubline.setVisibility(View.VISIBLE);
                txtOverdueSubline.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_text_secondary));
                txtOverdueSubline.setText(doneToday + (doneToday == 1 ? " card reviewed today" : " cards reviewed today"));
            } else {
                StreakCalculator.NextUpcoming next = StreakCalculator.findNextUpcoming(allTasks, todayStr);
                if (next != null) {
                    txtOverdueSubline.setVisibility(View.VISIBLE);
                    txtOverdueSubline.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_text_secondary));
                    txtOverdueSubline.setText(HumanCopyFormatter.formatNextDueProse(next.date, next.count, todayStr));
                } else {
                    txtOverdueSubline.setVisibility(View.GONE);
                }
            }
            btnHeroStartReview.setVisibility(View.GONE);
        }
    }

    private void renderWeekStrip() {
        MainActivity host = host();
        if (host == null || containerWeekStrip == null) return;
        containerWeekStrip.removeAllViews();

        float d = getResources().getDisplayMetrics().density;
        String[] week = DateUtils.weekDatesMonToSun(todayStr);
        Map<String, Subject> subjectMap = host.getSubjectMap();
        List<StudyTask> tasks = host.getAllTasks();

        int ink = ContextCompat.getColor(requireContext(), R.color.ar_text_primary);
        int onInk = ContextCompat.getColor(requireContext(), R.color.ar_on_ink);
        int onInkMuted = ContextCompat.getColor(requireContext(), R.color.ar_on_ink_muted);
        int surface = ContextCompat.getColor(requireContext(), R.color.ar_surface);
        int secondary = ContextCompat.getColor(requireContext(), R.color.ar_text_secondary);
        int primary = ContextCompat.getColor(requireContext(), R.color.ar_primary);

        Typeface sansMed = ResourcesCompat.getFont(requireContext(), R.font.dm_sans_medium);
        Typeface mono = ResourcesCompat.getFont(requireContext(), R.font.jetbrains_mono_regular);

        for (String day : week) {
            boolean isSelected = day.equals(selectedDate);
            boolean isToday = day.equals(todayStr);

            LinearLayout cell = new LinearLayout(requireContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding((int) (2 * d), (int) (8 * d), (int) (2 * d), (int) (8 * d));

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(12 * d);
            if (isSelected) {
                bg.setColor(ink);
            } else if (isToday) {
                bg.setColor(surface);
                bg.setStroke((int) (1.5f * d), primary);
            } else {
                bg.setColor(Color.TRANSPARENT);
            }
            cell.setBackground(bg);

            TextView tvDow = new TextView(requireContext());
            tvDow.setText(DateUtils.shortDayLabel(day).toUpperCase(Locale.US));
            tvDow.setTextSize(10f);
            tvDow.setGravity(Gravity.CENTER);
            if (sansMed != null) tvDow.setTypeface(sansMed);
            tvDow.setTextColor(isSelected ? onInkMuted : secondary);
            cell.addView(tvDow);

            TextView tvNum = new TextView(requireContext());
            tvNum.setText(DateUtils.dayOfMonthStr(day));
            tvNum.setTextSize(14f);
            if (mono != null) tvNum.setTypeface(mono);
            tvNum.setGravity(Gravity.CENTER);
            tvNum.setPadding(0, (int) (3 * d), 0, (int) (5 * d));
            tvNum.setTextColor(isSelected ? onInk : ink);
            cell.addView(tvNum);

            Set<String> dotColors = new LinkedHashSet<>();
            for (StudyTask t : tasks) {
                if (day.equals(t.getNextReview())) {
                    Subject s = subjectMap.get(t.getSubjectId());
                    dotColors.add(s != null ? s.getColor() : "#C07F5A");
                    if (dotColors.size() >= 3) break;
                }
            }

            LinearLayout dotsRow = new LinearLayout(requireContext());
            dotsRow.setOrientation(LinearLayout.HORIZONTAL);
            dotsRow.setGravity(Gravity.CENTER);
            dotsRow.setMinimumHeight((int) (6 * d));
            for (String hex : dotColors) {
                View dot = new View(requireContext());
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(isSelected ? onInk : ColorUtils.resolveAccentColor(requireContext(), hex, primary));
                dot.setBackground(dotBg);
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams((int) (5 * d), (int) (5 * d));
                dLp.setMargins((int) (1.5f * d), 0, (int) (1.5f * d), 0);
                dotsRow.addView(dot, dLp);
            }
            cell.addView(dotsRow);

            cell.setOnClickListener(v -> {
                selectedDate = day;
                doneExpanded = false;
                attachSelectedDayLogsListener();
                renderWeekStrip();
                renderAgenda();
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins((int) (2 * d), 0, (int) (2 * d), 0);
            containerWeekStrip.addView(cell, lp);
        }
    }

    private void renderAgenda() {
        MainActivity host = host();
        if (host == null) return;

        boolean isTodaySelected = selectedDate.equals(todayStr);
        boolean isFuture = selectedDate.compareTo(todayStr) > 0;

        if (isTodaySelected) {
            txtAgendaTitle.setText("DUE TODAY");
        } else {
            txtAgendaTitle.setText(HumanCopyFormatter.formatShortDate(selectedDate, todayStr).toUpperCase(Locale.US));
        }

        List<LedgerRowAdapter.RowItem> dueRows = new ArrayList<>();
        Map<String, Subject> subjectMap = host.getSubjectMap();

        for (StudyTask task : host.getAllTasks()) {
            if (!selectedDate.equals(task.getNextReview())) continue;
            Subject sub = subjectMap.get(task.getSubjectId());
            String statusLabel = isFuture ? "UPCOMING" : (isTodaySelected ? "DUE" : "OVERDUE");
            int statusColor = isFuture ? R.color.ar_text_muted
                    : (isTodaySelected ? R.color.ar_primary_text : R.color.ar_accent);
            dueRows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "SUBJECT",
                    sub != null ? sub.getColor() : "#C07F5A",
                    statusLabel,
                    statusColor,
                    task.getTitle(),
                    task.getNotes(),
                    HumanCopyFormatter.formatTaskMeta(task),
                    null,
                    false
            ));
        }

        List<ReviewLog> activeLogs = isTodaySelected ? todayLogs : selectedDayLogs;
        List<LedgerRowAdapter.RowItem> doneRows = new ArrayList<>();
        for (ReviewLog log : activeLogs) {
            Subject sub = subjectMap.get(log.getSubjectId());
            doneRows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "REVIEWED",
                    sub != null ? sub.getColor() : "#8C6B5A",
                    Sm2Algorithm.qualityLabel(log.getQuality()),
                    R.color.ar_completed_fg,
                    log.getTaskTitle() != null ? log.getTaskTitle() : "Completed Card",
                    null,
                    HumanCopyFormatter.formatCompletedMeta(log, todayStr),
                    null,
                    true
            ));
        }

        dueAdapter.submitList(dueRows);
        doneAdapter.submitList(doneRows);

        boolean noDueAndNoDone = dueRows.isEmpty() && doneRows.isEmpty();
        if (noDueAndNoDone) {
            txtAgendaEmpty.setVisibility(View.VISIBLE);
            if (host.getSubjects().isEmpty() && host.getAllTasks().isEmpty()) {
                txtAgendaEmpty.setText("Once you create a subject and add cards, your daily schedule appears here.");
            } else {
                txtAgendaEmpty.setText("No cards scheduled for this day.");
            }
        } else {
            txtAgendaEmpty.setVisibility(View.GONE);
        }

        if (doneRows.isEmpty()) {
            layoutDoneSection.setVisibility(View.GONE);
        } else {
            layoutDoneSection.setVisibility(View.VISIBLE);
            String prefix = isTodaySelected ? "Done today (" : "Done (";
            txtDoneToggleLabel.setText(prefix + doneRows.size() + ")");
            applyDoneDrawerState();
        }
    }

    private void applyDoneDrawerState() {
        recyclerDone.setVisibility(doneExpanded ? View.VISIBLE : View.GONE);
        imgDoneChevron.setRotation(doneExpanded ? 180f : 0f);
        layoutDoneToggle.setContentDescription(
                txtDoneToggleLabel.getText() + ", " + (doneExpanded ? "expanded, tap to collapse" : "collapsed, tap to expand"));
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
            return "You're offline. We'll sync your card box as soon as you reconnect.";
        }
        if (rawError != null) {
            String lower = rawError.toLowerCase(Locale.US);
            if (lower.contains("not signed in") || lower.contains("unauthenticated")) {
                return "Your session expired. Sign in again to sync your cards.";
            }
            if (lower.contains("permission")) {
                return "We couldn't verify access to your card box. Try again shortly.";
            }
            if (lower.contains("unavailable") || lower.contains("network")
                    || lower.contains("offline") || lower.contains("timeout")
                    || lower.contains("resolve host")) {
                return "Couldn't reach the server. Check your connection and try again.";
            }
        }
        return "Couldn't sync your cards right now. Check your connection and try again.";
    }
}
