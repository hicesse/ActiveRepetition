package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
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
 * Editorial Daily Ledger tab: Typographic due focal block, flat 7-day Week Strip, and hairline RecyclerView agenda.
 */
public class HomeFragment extends Fragment implements MainActivity.TabRefreshable {

    private TextView txtTodayDate;
    private TextView txtGreetingLine;
    private TextView txtStreakBadge;
    private TextView txtDueBigNumber;
    private TextView txtDueHeadline;
    private TextView txtOverdueSubline;
    private MaterialButton btnHeroStartReview;
    private LinearLayout containerWeekStrip;
    private TextView txtAgendaTitle;
    private TextView txtAgendaEmpty;
    private LedgerRowAdapter agendaAdapter;

    private String todayStr;
    private String selectedDate;
    private String primaryCtaMode = ReviewActivity.MODE_TODAY;

    private final List<ReviewLog> selectedDayLogs = new ArrayList<>();
    private ListenerRegistration dayLogsReg;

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
        txtStreakBadge = view.findViewById(R.id.txtStreakBadge);
        txtDueBigNumber = view.findViewById(R.id.txtDueBigNumber);
        txtDueHeadline = view.findViewById(R.id.txtDueHeadline);
        txtOverdueSubline = view.findViewById(R.id.txtOverdueSubline);
        btnHeroStartReview = view.findViewById(R.id.btnHeroStartReview);
        containerWeekStrip = view.findViewById(R.id.containerWeekStrip);
        txtAgendaTitle = view.findViewById(R.id.txtAgendaTitle);
        txtAgendaEmpty = view.findViewById(R.id.txtHomeAgendaEmpty);

        RecyclerView recycler = view.findViewById(R.id.recyclerHomeAgenda);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        agendaAdapter = new LedgerRowAdapter(null);
        recycler.setAdapter(agendaAdapter);

        btnHeroStartReview.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ReviewActivity.class);
            intent.putExtra(ReviewActivity.EXTRA_MODE, primaryCtaMode);
            intent.putExtra(ReviewActivity.EXTRA_AUTO_START, true);
            startActivity(intent);
        });

        view.findViewById(R.id.btnOpenFullCalendar).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CalendarActivity.class)));

        view.findViewById(R.id.btnAgendaAddTask).setOnClickListener(v -> {
            MainActivity host = host();
            if (host == null) return;
            if (host.getSubjects().isEmpty()) {
                Toast.makeText(requireContext(), "Create a subject first.", Toast.LENGTH_SHORT).show();
                host.switchToTab(R.id.nav_subjects);
            } else {
                TaskDialogHelper.showTaskDialog(
                        requireContext(), host.getRepo(), host.getSubjects(), null, null, selectedDate);
            }
        });

        onDataUpdated();
    }

    @Override
    public void onStart() {
        super.onStart();
        todayStr = DateUtils.todayStr();
        attachSelectedDayLogsListener();
        onDataUpdated();
    }

    @Override
    public void onStop() {
        super.onStop();
        if (dayLogsReg != null) {
            dayLogsReg.remove();
            dayLogsReg = null;
        }
    }

    @Nullable
    private MainActivity host() {
        return getActivity() instanceof MainActivity ? (MainActivity) getActivity() : null;
    }

    private void attachSelectedDayLogsListener() {
        MainActivity host = host();
        if (host == null) return;
        if (dayLogsReg != null) {
            dayLogsReg.remove();
            dayLogsReg = null;
        }
        selectedDayLogs.clear();
        dayLogsReg = host.getRepo().listenReviewLogsForDate(selectedDate,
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
                        // Non-fatal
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
            txtStreakBadge.setVisibility(View.VISIBLE);
            txtStreakBadge.setText(streak + "D STREAK");
        } else {
            txtStreakBadge.setVisibility(View.GONE);
        }

        int dueToday = 0;
        int overdue = 0;
        for (StudyTask t : host.getAllTasks()) {
            if (!t.isReviewableOn(todayStr) || t.getNextReview() == null) continue;
            int cmp = t.getNextReview().compareTo(todayStr);
            if (cmp == 0) dueToday++;
            else if (cmp < 0) overdue++;
        }

        if (dueToday > 0) {
            primaryCtaMode = ReviewActivity.MODE_TODAY;
            txtDueBigNumber.setText(String.valueOf(dueToday));
            txtDueBigNumber.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_text_primary));
            txtDueHeadline.setText(dueToday == 1 ? "task due today" : "tasks due today");
            if (overdue > 0) {
                txtOverdueSubline.setVisibility(View.VISIBLE);
                txtOverdueSubline.setText("+ " + overdue + " overdue");
            } else {
                txtOverdueSubline.setVisibility(View.GONE);
            }
            btnHeroStartReview.setVisibility(View.VISIBLE);
            btnHeroStartReview.setText("Begin Today's Review");
        } else if (overdue > 0) {
            primaryCtaMode = ReviewActivity.MODE_OVERDUE;
            txtDueBigNumber.setText(String.valueOf(overdue));
            txtDueBigNumber.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_accent));
            txtDueHeadline.setText(overdue == 1 ? "overdue task waiting" : "overdue tasks waiting");
            txtOverdueSubline.setVisibility(View.GONE);
            btnHeroStartReview.setVisibility(View.VISIBLE);
            btnHeroStartReview.setText("Catch Up Overdue");
        } else {
            txtDueBigNumber.setText("0");
            txtDueBigNumber.setTextColor(ContextCompat.getColor(requireContext(), R.color.ar_success));
            txtDueHeadline.setText("Ledger clear for today.");
            txtOverdueSubline.setVisibility(View.GONE);
            btnHeroStartReview.setVisibility(View.GONE);
        }

        renderWeekStrip();
        renderAgenda();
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

        for (String day : week) {
            boolean isSelected = day.equals(selectedDate);
            boolean isToday = day.equals(todayStr);

            LinearLayout cell = new LinearLayout(requireContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding((int) (2 * d), (int) (8 * d), (int) (2 * d), (int) (8 * d));

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(8 * d);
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
            tvDow.setTextColor(isSelected ? onInkMuted : secondary);
            cell.addView(tvDow);

            TextView tvNum = new TextView(requireContext());
            tvNum.setText(DateUtils.dayOfMonthStr(day));
            tvNum.setTextSize(15f);
            tvNum.setTypeface(null, android.graphics.Typeface.BOLD);
            tvNum.setGravity(Gravity.CENTER);
            tvNum.setPadding(0, (int) (3 * d), 0, (int) (5 * d));
            tvNum.setTextColor(isSelected ? onInk : ink);
            cell.addView(tvNum);

            Set<String> dotColors = new LinkedHashSet<>();
            for (StudyTask t : tasks) {
                if (day.equals(t.getNextReview())) {
                    Subject s = subjectMap.get(t.getSubjectId());
                    dotColors.add(s != null ? s.getColor() : "#1B4332");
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

        txtAgendaTitle.setText(selectedDate.equals(todayStr)
                ? "TODAY'S AGENDA"
                : DateUtils.formatDisplayDate(selectedDate).toUpperCase(Locale.US));

        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        Map<String, Subject> subjectMap = host.getSubjectMap();
        boolean isFuture = selectedDate.compareTo(todayStr) > 0;

        for (StudyTask task : host.getAllTasks()) {
            if (!selectedDate.equals(task.getNextReview())) continue;
            Subject sub = subjectMap.get(task.getSubjectId());
            String statusLabel = isFuture ? "SCHEDULED" : (selectedDate.equals(todayStr) ? "DUE" : "OVERDUE");
            int statusColor = isFuture ? R.color.ar_text_muted
                    : (selectedDate.equals(todayStr) ? R.color.ar_primary : R.color.ar_accent);
            String meta = String.format(Locale.US, "%dd · EF %.2f · %dr",
                    task.getIntervalDays(), task.getEaseFactor(), task.getRepetitions());
            rows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "SUBJECT",
                    sub != null ? sub.getColor() : "#1B4332",
                    statusLabel,
                    statusColor,
                    task.getTitle(),
                    task.getNotes(),
                    meta,
                    null
            ));
        }

        for (ReviewLog log : selectedDayLogs) {
            Subject sub = subjectMap.get(log.getSubjectId());
            String meta = String.format(Locale.US, "%s · next %s (%dd)",
                    Sm2Algorithm.qualityLabel(log.getQuality()),
                    log.getNextReview(),
                    log.getIntervalDays());
            rows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "REVIEWED",
                    sub != null ? sub.getColor() : "#57534E",
                    "DONE · Q" + log.getQuality(),
                    R.color.ar_success,
                    log.getTaskTitle() != null ? log.getTaskTitle() : "Completed Task",
                    null,
                    meta,
                    null
            ));
        }

        txtAgendaEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        agendaAdapter.submitList(rows);
    }
}
