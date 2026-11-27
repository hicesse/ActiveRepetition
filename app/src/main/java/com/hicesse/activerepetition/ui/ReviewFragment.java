package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.StreakCalculator;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Split Tonal Review Hub: recessed top band with underline tabs + hairline RecyclerView queue.
 */
public class ReviewFragment extends Fragment implements MainActivity.TabRefreshable {

    private LinearLayout layoutCaughtUp;
    private TextView txtCaughtUpSub;
    private TextView txtNextUpcoming;
    private LinearLayout layoutActive;
    private TextView tabToday;
    private TextView tabOverdue;
    private View indToday;
    private View indOverdue;
    private TextView txtEstimate;
    private MaterialButton btnLaunch;
    private LedgerRowAdapter queueAdapter;

    private String selectedTab = ReviewActivity.MODE_TODAY;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_review, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        layoutCaughtUp = view.findViewById(R.id.layoutHubCaughtUp);
        txtCaughtUpSub = view.findViewById(R.id.txtHubCaughtUpSub);
        txtNextUpcoming = view.findViewById(R.id.txtHubNextUpcoming);
        layoutActive = view.findViewById(R.id.layoutHubActive);
        tabToday = view.findViewById(R.id.tabHubToday);
        tabOverdue = view.findViewById(R.id.tabHubOverdue);
        indToday = view.findViewById(R.id.indHubToday);
        indOverdue = view.findViewById(R.id.indHubOverdue);
        txtEstimate = view.findViewById(R.id.txtHubEstimate);
        btnLaunch = view.findViewById(R.id.btnHubLaunch);

        RecyclerView recycler = view.findViewById(R.id.recyclerHubQueue);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        queueAdapter = new LedgerRowAdapter(null);
        recycler.setAdapter(queueAdapter);

        view.findViewById(R.id.btnHubOpenCalendar).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CalendarActivity.class)));

        view.findViewById(R.id.tabHubTodayWrap).setOnClickListener(v -> {
            selectedTab = ReviewActivity.MODE_TODAY;
            onDataUpdated();
        });

        view.findViewById(R.id.tabHubOverdueWrap).setOnClickListener(v -> {
            selectedTab = ReviewActivity.MODE_OVERDUE;
            onDataUpdated();
        });

        btnLaunch.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ReviewActivity.class);
            intent.putExtra(ReviewActivity.EXTRA_MODE, selectedTab);
            intent.putExtra(ReviewActivity.EXTRA_AUTO_START, true);
            startActivity(intent);
        });

        onDataUpdated();
    }

    @Override
    public void onDataUpdated() {
        if (!isAdded() || getView() == null) return;
        MainActivity host = getActivity() instanceof MainActivity ? (MainActivity) getActivity() : null;
        if (host == null) return;

        String today = DateUtils.todayStr();
        List<StudyTask> todayList = new ArrayList<>();
        List<StudyTask> overdueList = new ArrayList<>();

        for (StudyTask t : host.getAllTasks()) {
            if (!t.isReviewableOn(today) || t.getNextReview() == null) continue;
            int cmp = t.getNextReview().compareTo(today);
            if (cmp == 0) todayList.add(t);
            else if (cmp < 0) overdueList.add(t);
        }

        if (todayList.isEmpty() && overdueList.isEmpty()) {
            layoutCaughtUp.setVisibility(View.VISIBLE);
            layoutActive.setVisibility(View.GONE);
            txtCaughtUpSub.setText("Every scheduled recall item for " + DateUtils.formatDisplayDate(today) + " is complete.");
            StreakCalculator.NextUpcoming next = StreakCalculator.findNextUpcoming(host.getAllTasks(), today);
            if (next != null) {
                String tomorrow = DateUtils.tomorrowStr(today);
                String label = tomorrow.equals(next.date)
                        ? "TOMORROW"
                        : DateUtils.formatDisplayDate(next.date).toUpperCase(Locale.US);
                txtNextUpcoming.setText("NEXT SCHEDULED · " + label + " (" + next.count
                        + (next.count == 1 ? " TASK)" : " TASKS)"));
                txtNextUpcoming.setVisibility(View.VISIBLE);
            } else {
                txtNextUpcoming.setVisibility(View.GONE);
            }
            return;
        }

        layoutCaughtUp.setVisibility(View.GONE);
        layoutActive.setVisibility(View.VISIBLE);

        if (ReviewActivity.MODE_TODAY.equals(selectedTab) && todayList.isEmpty() && !overdueList.isEmpty()) {
            selectedTab = ReviewActivity.MODE_OVERDUE;
        } else if (ReviewActivity.MODE_OVERDUE.equals(selectedTab) && overdueList.isEmpty() && !todayList.isEmpty()) {
            selectedTab = ReviewActivity.MODE_TODAY;
        }

        tabToday.setText("TODAY · " + todayList.size());
        tabOverdue.setText("OVERDUE · " + overdueList.size());

        boolean isToday = ReviewActivity.MODE_TODAY.equals(selectedTab);
        int activeInk = ContextCompat.getColor(requireContext(), R.color.ar_text_primary);
        int mutedInk = ContextCompat.getColor(requireContext(), R.color.ar_text_muted);

        tabToday.setTextColor(isToday ? activeInk : mutedInk);
        indToday.setVisibility(isToday ? View.VISIBLE : View.INVISIBLE);

        tabOverdue.setTextColor(!isToday ? ContextCompat.getColor(requireContext(), R.color.ar_accent) : mutedInk);
        indOverdue.setVisibility(!isToday ? View.VISIBLE : View.INVISIBLE);

        List<StudyTask> activeList = isToday ? todayList : overdueList;
        int estMin = Math.max(1, (int) Math.ceil(activeList.size() * 1.5));
        txtEstimate.setText(activeList.size() + (activeList.size() == 1 ? " CARD" : " CARDS")
                + " · EST. ~" + estMin + " MIN");

        btnLaunch.setEnabled(!activeList.isEmpty());
        btnLaunch.setText(isToday ? "Start Today's Session" : "Catch Up Overdue");

        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        Map<String, Subject> subjectMap = host.getSubjectMap();
        for (StudyTask task : activeList) {
            Subject sub = subjectMap.get(task.getSubjectId());
            // Keep queue rows clean and human-readable; technical SM-2 metrics stay on Subject Tasks & Review Card
            String contextLine;
            if (!isToday && task.getNextReview() != null) {
                contextLine = "Scheduled for " + DateUtils.formatDisplayDate(task.getNextReview());
            } else if (task.getRepetitions() <= 0) {
                contextLine = "New item";
            } else {
                contextLine = "Review #" + (task.getRepetitions() + 1);
            }
            rows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "SUBJECT",
                    sub != null ? sub.getColor() : "#1B4332",
                    isToday ? "DUE" : "OVERDUE",
                    isToday ? R.color.ar_primary : R.color.ar_accent,
                    task.getTitle(),
                    null,
                    contextLine,
                    null
            ));
        }
        queueAdapter.submitList(rows);
    }
}
