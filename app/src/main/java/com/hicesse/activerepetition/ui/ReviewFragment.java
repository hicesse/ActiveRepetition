package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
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
 * The Card Catalog Review Queue: segmented pill tabs, stacked-deck preview of due cards,
 * estimated time badge, human-readable UP NEXT list, distinct first-run vs caught-up states,
 * and offline/sync status banners.
 */
public class ReviewFragment extends Fragment implements MainActivity.TabRefreshable {

    private View layoutLoading;
    private View layoutStatusBanner;
    private ImageView imgStatusIcon;
    private TextView txtStatusTitle;
    private TextView txtStatusMessage;
    private MaterialButton btnStatusRetry;

    private LinearLayout layoutFirstRun;
    private TextView txtFirstRunSub;
    private MaterialButton btnFirstRunAction;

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
    private boolean hostDataLoaded = true;
    @Nullable
    private String hostSyncError = null;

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

        layoutLoading = view.findViewById(R.id.layoutReviewLoading);
        layoutStatusBanner = view.findViewById(R.id.layoutReviewStatusBanner);
        imgStatusIcon = view.findViewById(R.id.imgReviewStatusIcon);
        txtStatusTitle = view.findViewById(R.id.txtReviewStatusTitle);
        txtStatusMessage = view.findViewById(R.id.txtReviewStatusMessage);
        btnStatusRetry = view.findViewById(R.id.btnReviewStatusRetry);

        layoutFirstRun = view.findViewById(R.id.layoutHubFirstRun);
        txtFirstRunSub = view.findViewById(R.id.txtHubFirstRunSub);
        btnFirstRunAction = view.findViewById(R.id.btnHubFirstRunAction);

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

        btnStatusRetry.setOnClickListener(v -> handleRetry());

        btnFirstRunAction.setOnClickListener(v -> {
            MainActivity host = host();
            if (host == null) return;
            if (host.getSubjects().isEmpty()) {
                SubjectDialogHelper.showSubjectDialog(requireContext(), host.getRepo(), null);
            } else {
                TaskDialogHelper.showTaskDialog(
                        requireContext(), host.getRepo(), host.getSubjects(), null, null, DateUtils.todayStr());
            }
        });

        view.findViewById(R.id.btnHubOpenCalendar).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), CalendarActivity.class);
            MainActivity host = host();
            if (host != null) {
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

        MainActivity host = host();
        if (host != null) {
            hostDataLoaded = host.isInitialSyncComplete();
            hostSyncError = host.getLastSyncError();
        }
        onDataUpdated();
    }

    @Override
    public void onResume() {
        super.onResume();
        onDataUpdated();
    }

    /**
     * Hook for MainActivity (Step 3 integration) to push initial-load & sync-error state.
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
        hostSyncError = null;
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

    @Override
    public void onDataUpdated() {
        if (!isAdded() || getView() == null) return;
        MainActivity host = host();
        if (host == null) return;

        List<Subject> subjects = host.getSubjects();
        List<StudyTask> allTasks = host.getAllTasks();
        boolean offline = isDeviceOffline(requireContext());
        boolean hasAnyData = !subjects.isEmpty() || !allTasks.isEmpty();

        // 1. Offline with zero cached items -> show calm offline banner, hide misleading empty/caught-up cards
        if (offline && !hasAnyData) {
            layoutLoading.setVisibility(View.GONE);
            showStatusBanner(
                    false,
                    "You're offline",
                    "Reconnect to load your review queue.",
                    "Try again");
            layoutFirstRun.setVisibility(View.GONE);
            layoutCaughtUp.setVisibility(View.GONE);
            layoutActive.setVisibility(View.GONE);
            return;
        }

        // 2. Initial loading (online, before first Firestore snapshot)
        if (!hostDataLoaded && !hasAnyData && hostSyncError == null) {
            layoutLoading.setVisibility(View.VISIBLE);
            layoutStatusBanner.setVisibility(View.GONE);
            layoutFirstRun.setVisibility(View.GONE);
            layoutCaughtUp.setVisibility(View.GONE);
            layoutActive.setVisibility(View.GONE);
            return;
        }

        layoutLoading.setVisibility(View.GONE);

        // 3. Sync error or offline-with-cached-data banner
        if (hostSyncError != null) {
            showStatusBanner(
                    true,
                    "Couldn't sync review queue",
                    friendlySyncError(hostSyncError, offline),
                    "Try again");
            if (!hasAnyData) {
                layoutFirstRun.setVisibility(View.GONE);
                layoutCaughtUp.setVisibility(View.GONE);
                layoutActive.setVisibility(View.GONE);
                return;
            }
        } else if (offline) {
            showStatusBanner(
                    false,
                    "You're offline",
                    "Showing saved cards. Reviews completed offline will sync once you reconnect.",
                    "Retry");
        } else {
            layoutStatusBanner.setVisibility(View.GONE);
        }

        // 4. First-run empty state: 0 cards exist anywhere in the account
        if (allTasks.isEmpty()) {
            layoutFirstRun.setVisibility(View.VISIBLE);
            layoutCaughtUp.setVisibility(View.GONE);
            layoutActive.setVisibility(View.GONE);
            if (subjects.isEmpty()) {
                txtFirstRunSub.setText("Create a subject divider first, then file study cards to build your daily review queue.");
                btnFirstRunAction.setText("Create first subject");
            } else {
                txtFirstRunSub.setText("Add your first study card to start spaced-repetition reviews.");
                btnFirstRunAction.setText("Add a card");
            }
            return;
        }

        layoutFirstRun.setVisibility(View.GONE);

        String today = DateUtils.todayStr();
        List<StudyTask> todayList = new ArrayList<>();
        List<StudyTask> overdueList = new ArrayList<>();

        for (StudyTask t : allTasks) {
            if (!t.isReviewableOn(today) || t.getNextReview() == null) continue;
            int cmp = t.getNextReview().compareTo(today);
            if (cmp == 0) todayList.add(t);
            else if (cmp < 0) overdueList.add(t);
        }

        // 5. Cards exist, all caught up for today
        if (todayList.isEmpty() && overdueList.isEmpty()) {
            layoutCaughtUp.setVisibility(View.VISIBLE);
            layoutActive.setVisibility(View.GONE);
            txtCaughtUpSub.setText("All caught up for " + DateUtils.formatDisplayDate(today) + ".");
            StreakCalculator.NextUpcoming next = StreakCalculator.findNextUpcoming(allTasks, today);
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
            return "You're offline. Reconnect to sync your review queue.";
        }
        if (rawError != null) {
            String lower = rawError.toLowerCase(Locale.US);
            if (lower.contains("not signed in") || lower.contains("unauthenticated")) {
                return "Your session expired. Sign in again to load your review queue.";
            }
            if (lower.contains("permission")) {
                return "We couldn't verify access to your cards. Try again shortly.";
            }
            if (lower.contains("unavailable") || lower.contains("network")
                    || lower.contains("offline") || lower.contains("timeout")
                    || lower.contains("resolve host")) {
                return "Couldn't reach the server. Check your connection and try again.";
            }
        }
        return "Couldn't load your review queue right now. Check your connection and try again.";
    }
}
