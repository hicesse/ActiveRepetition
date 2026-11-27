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
import java.util.Map;

/**
 * The Card Catalog Review Queue: segmented pill tabs, stacked-deck preview of due cards,
 * estimated time badge, and human-readable UP NEXT list.
 */
public class ReviewFragment extends Fragment implements MainActivity.TabRefreshable {

    private LinearLayout layoutCaughtUp;
    private TextView txtCaughtUpSub;
    private TextView txtNextUpcoming;
    private LinearLayout layoutActive;
    private View tabTodayWrap;
    private View tabOverdueWrap;
    private TextView tabToday;
    private TextView tabOverdue;
    private View viewPreviewBack1;
    private View viewPreviewBack2;
    private View cardPreviewFront;
    private View viewPreviewSubjectBand;
    private TextView txtPreviewSubject;
    private TextView txtEstimate;
    private TextView txtPreviewTitle;
    private TextView txtPreviewSubline;
    private MaterialButton btnLaunch;
    private TextView txtUpNextHeader;
    private RecyclerView recyclerQueue;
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
        tabTodayWrap = view.findViewById(R.id.tabHubTodayWrap);
        tabOverdueWrap = view.findViewById(R.id.tabHubOverdueWrap);
        tabToday = view.findViewById(R.id.tabHubToday);
        tabOverdue = view.findViewById(R.id.tabHubOverdue);
        viewPreviewBack1 = view.findViewById(R.id.viewPreviewBack1);
        viewPreviewBack2 = view.findViewById(R.id.viewPreviewBack2);
        cardPreviewFront = view.findViewById(R.id.cardPreviewFront);
        viewPreviewSubjectBand = view.findViewById(R.id.viewPreviewSubjectBand);
        txtPreviewSubject = view.findViewById(R.id.txtPreviewSubject);
        txtEstimate = view.findViewById(R.id.txtHubEstimate);
        txtPreviewTitle = view.findViewById(R.id.txtPreviewTitle);
        txtPreviewSubline = view.findViewById(R.id.txtPreviewSubline);
        btnLaunch = view.findViewById(R.id.btnHubLaunch);
        txtUpNextHeader = view.findViewById(R.id.txtHubUpNextHeader);

        cardPreviewFront.setClipToOutline(true);

        recyclerQueue = view.findViewById(R.id.recyclerHubQueue);
        recyclerQueue.setLayoutManager(new LinearLayoutManager(requireContext()));
        queueAdapter = new LedgerRowAdapter(null);
        queueAdapter.setFlushHorizontal(true);
        recyclerQueue.setAdapter(queueAdapter);

        view.findViewById(R.id.btnHubOpenCalendar).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), CalendarActivity.class);
            if (getActivity() instanceof MainActivity) {
                MainActivity host = (MainActivity) getActivity();
                intent.putStringArrayListExtra(
                        CalendarActivity.EXTRA_REVIEWED_DATES,
                        new ArrayList<>(host.getAllReviewDates()));
            }
            startActivity(intent);
        });

        tabTodayWrap.setOnClickListener(v -> {
            selectedTab = ReviewActivity.MODE_TODAY;
            onDataUpdated();
        });

        tabOverdueWrap.setOnClickListener(v -> {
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
            txtCaughtUpSub.setText("All caught up for " + DateUtils.formatDisplayDate(today) + ".");
            StreakCalculator.NextUpcoming next = StreakCalculator.findNextUpcoming(host.getAllTasks(), today);
            if (next != null) {
                txtNextUpcoming.setText(HumanCopyFormatter.formatNextDueProse(next.date, next.count, today));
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

        tabToday.setText("Today · " + todayList.size());
        tabOverdue.setText("Overdue · " + overdueList.size());

        boolean isToday = ReviewActivity.MODE_TODAY.equals(selectedTab);
        int activeInk = ContextCompat.getColor(requireContext(), R.color.ar_text_primary);
        int accentInk = ContextCompat.getColor(requireContext(), R.color.ar_accent);
        int mutedInk = ContextCompat.getColor(requireContext(), R.color.ar_text_muted);

        tabTodayWrap.setBackgroundResource(isToday ? R.drawable.bg_index_card : 0);
        tabToday.setTextColor(isToday ? activeInk : mutedInk);

        tabOverdueWrap.setBackgroundResource(!isToday ? R.drawable.bg_index_card : 0);
        tabOverdue.setTextColor(!isToday ? accentInk : mutedInk);

        List<StudyTask> activeList = isToday ? todayList : overdueList;
        Map<String, Subject> subjectMap = host.getSubjectMap();

        // Populate Stacked-Deck Preview Hero
        int count = activeList.size();
        int estMin = Math.max(1, (int) Math.ceil(count * 1.5));
        txtEstimate.setText(count + (count == 1 ? " card" : " cards") + " · ~" + estMin + " min");

        viewPreviewBack1.setVisibility(count >= 2 ? View.VISIBLE : View.GONE);
        viewPreviewBack2.setVisibility(count >= 3 ? View.VISIBLE : View.GONE);

        if (!activeList.isEmpty()) {
            StudyTask first = activeList.get(0);
            Subject firstSub = subjectMap.get(first.getSubjectId());
            ColorUtils.styleTopBand(viewPreviewSubjectBand, firstSub != null ? firstSub.getColor() : "#C07F5A");
            txtPreviewSubject.setText(firstSub != null ? firstSub.getTitle() : "SUBJECT");
            txtPreviewTitle.setText(first.getTitle());
            if (count == 1) {
                txtPreviewSubline.setText("Ready to review");
            } else {
                int behind = count - 1;
                txtPreviewSubline.setText("+ " + behind + (behind == 1 ? " more card" : " more cards")
                        + " waiting in this stack");
            }
        }

        btnLaunch.setEnabled(!activeList.isEmpty());
        btnLaunch.setText(isToday ? "Begin review" : "Catch up overdue");

        // UP NEXT starts from the 2nd card (1st card is already previewed in the deck above)
        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (int i = 1; i < activeList.size(); i++) {
            StudyTask task = activeList.get(i);
            Subject sub = subjectMap.get(task.getSubjectId());
            String contextLine = isToday
                    ? HumanCopyFormatter.formatTaskMeta(task)
                    : HumanCopyFormatter.formatOverdueMeta(task, today);
            rows.add(new LedgerRowAdapter.RowItem(
                    sub != null ? sub.getTitle() : "SUBJECT",
                    sub != null ? sub.getColor() : "#C07F5A",
                    isToday ? "DUE" : "OVERDUE",
                    isToday ? R.color.ar_primary_text : R.color.ar_accent,
                    task.getTitle(),
                    null,
                    contextLine,
                    null,
                    false
            ));
        }
        boolean hasUpNext = !rows.isEmpty();
        txtUpNextHeader.setVisibility(hasUpNext ? View.VISIBLE : View.GONE);
        recyclerQueue.setVisibility(hasUpNext ? View.VISIBLE : View.GONE);
        queueAdapter.submitList(rows);
    }
}
