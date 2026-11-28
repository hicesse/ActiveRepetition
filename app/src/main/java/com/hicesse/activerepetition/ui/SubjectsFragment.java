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
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Card Catalog Divider-Tab Subjects screen.
 * Computes per-subject due counts and mastery (share of cards with intervalDays >= 21 days)
 * purely in-memory from already-loaded cards (zero extra Firestore reads).
 */
public class SubjectsFragment extends Fragment implements MainActivity.TabRefreshable {

    /** Mastery threshold: a card is considered mastered once its SM-2 interval reaches 21+ days. */
    public static final int MASTERY_INTERVAL_DAYS = 21;

    private TextView txtEyebrow;
    private View layoutLoading;
    private View layoutStatusBanner;
    private ImageView imgStatusIcon;
    private TextView txtStatusTitle;
    private TextView txtStatusMessage;
    private MaterialButton btnStatusRetry;
    private View scrollEmpty;
    private RecyclerView recycler;
    private SubjectIndexAdapter adapter;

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
        return inflater.inflate(R.layout.fragment_subjects, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        txtEyebrow = view.findViewById(R.id.txtSubjectsEyebrow);
        layoutLoading = view.findViewById(R.id.layoutSubjectsLoading);
        layoutStatusBanner = view.findViewById(R.id.layoutSubjectsStatusBanner);
        imgStatusIcon = view.findViewById(R.id.imgSubjectsStatusIcon);
        txtStatusTitle = view.findViewById(R.id.txtSubjectsStatusTitle);
        txtStatusMessage = view.findViewById(R.id.txtSubjectsStatusMessage);
        btnStatusRetry = view.findViewById(R.id.btnSubjectsStatusRetry);
        scrollEmpty = view.findViewById(R.id.scrollSubjectsEmpty);

        recycler = view.findViewById(R.id.recyclerSubjects);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new SubjectIndexAdapter(new SubjectIndexAdapter.SubjectIndexListener() {
            @Override
            public void onSubjectClick(Subject subject) {
                Intent intent = new Intent(requireContext(), SubjectTasksActivity.class);
                intent.putExtra(SubjectTasksActivity.EXTRA_SUBJECT_ID, subject.getId());
                intent.putExtra(SubjectTasksActivity.EXTRA_SUBJECT_TITLE, subject.getTitle());
                intent.putExtra(SubjectTasksActivity.EXTRA_SUBJECT_DESC, subject.getDescription());
                intent.putExtra(SubjectTasksActivity.EXTRA_SUBJECT_COLOR, subject.getColor());
                startActivity(intent);
            }

            @Override
            public void onEditSubject(Subject subject) {
                MainActivity host = host();
                if (host != null) {
                    SubjectDialogHelper.showSubjectDialog(requireContext(), host.getRepo(), subject);
                }
            }

            @Override
            public void onDeleteSubject(Subject subject) {
                MainActivity host = host();
                if (host != null) {
                    confirmDeleteSubject(host, subject);
                }
            }
        });
        recycler.setAdapter(adapter);

        View.OnClickListener openNewSubject = v -> {
            MainActivity host = host();
            if (host != null) {
                SubjectDialogHelper.showSubjectDialog(requireContext(), host.getRepo(), null);
            }
        };
        view.findViewById(R.id.btnAddSubject).setOnClickListener(openNewSubject);
        view.findViewById(R.id.btnSubjectsCreateFirst).setOnClickListener(openNewSubject);
        btnStatusRetry.setOnClickListener(v -> handleRetry());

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
        boolean offline = isDeviceOffline(requireContext());

        // 1. Offline with zero cached subjects
        if (offline && subjects.isEmpty()) {
            txtEyebrow.setText("CARD BOX · OFFLINE");
            layoutLoading.setVisibility(View.GONE);
            showStatusBanner(
                    false,
                    "You're offline",
                    "Reconnect to load your subjects and study cards.",
                    "Try again");
            scrollEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.GONE);
            return;
        }

        // 2. Initial loading (online, before first Firestore snapshot)
        if (!hostDataLoaded && subjects.isEmpty() && hostSyncError == null) {
            txtEyebrow.setText("CARD BOX");
            layoutLoading.setVisibility(View.VISIBLE);
            layoutStatusBanner.setVisibility(View.GONE);
            scrollEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.GONE);
            return;
        }

        layoutLoading.setVisibility(View.GONE);

        // 3. Sync error or offline-with-cached-subjects banner
        if (hostSyncError != null) {
            showStatusBanner(
                    true,
                    "Couldn't sync subjects",
                    friendlySyncError(hostSyncError, offline),
                    "Try again");
            if (subjects.isEmpty()) {
                txtEyebrow.setText("CARD BOX");
                scrollEmpty.setVisibility(View.GONE);
                recycler.setVisibility(View.GONE);
                return;
            }
        } else if (offline) {
            showStatusBanner(
                    false,
                    "You're offline",
                    "Showing saved subjects. Changes will sync when you reconnect.",
                    "Retry");
        } else {
            layoutStatusBanner.setVisibility(View.GONE);
        }

        String today = DateUtils.todayStr();

        // Compute total, due, and 4-stage distribution purely in-memory from already-loaded cards:
        //  New (reps == 0) | Learning (reps >= 1 & interval < 6) | Maturing (6 <= interval < 21) | Mastered (interval >= 21)
        Map<String, int[]> accum = new HashMap<>();
        for (StudyTask t : host.getAllTasks()) {
            String subId = t.getSubjectId();
            if (subId == null) continue;
            int[] counts = accum.get(subId);
            if (counts == null) {
                counts = new int[6]; // [total, due, new, learning, maturing, mastered]
                accum.put(subId, counts);
            }
            counts[0]++;
            if (t.isReviewableOn(today)) {
                counts[1]++;
            }
            if (t.getRepetitions() <= 0) {
                counts[2]++;
            } else if (t.getIntervalDays() >= MASTERY_INTERVAL_DAYS) {
                counts[5]++;
            } else if (t.getIntervalDays() >= 6) {
                counts[4]++;
            } else {
                counts[3]++;
            }
        }

        Map<String, SubjectIndexAdapter.SubjectStats> statsMap = new HashMap<>();
        for (Map.Entry<String, int[]> e : accum.entrySet()) {
            int[] c = e.getValue();
            statsMap.put(e.getKey(), new SubjectIndexAdapter.SubjectStats(
                    c[0], c[1], c[2], c[3], c[4], c[5]));
        }

        if (subjects.isEmpty()) {
            txtEyebrow.setText("CARD BOX");
            scrollEmpty.setVisibility(View.VISIBLE);
            recycler.setVisibility(View.GONE);
        } else {
            txtEyebrow.setText("CARD BOX · " + subjects.size() + (subjects.size() == 1 ? " SUBJECT" : " SUBJECTS"));
            scrollEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.VISIBLE);
        }
        adapter.submitData(subjects, statsMap);
    }

    private void confirmDeleteSubject(MainActivity host, Subject sub) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete subject")
                .setMessage("Delete \"" + sub.getTitle() + "\" and all of its cards?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        host.getRepo().deleteSubjectCascade(sub.getId(), new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (isAdded()) {
                                    TaskDialogHelper.showStyledFeedback(requireContext(), "Subject deleted");
                                }
                            }

                            @Override
                            public void onError(String errorMessage) {
                                if (isAdded()) {
                                    TaskDialogHelper.showStyledFeedback(
                                            requireContext(),
                                            friendlySyncError(errorMessage, isDeviceOffline(requireContext())));
                                }
                            }
                        }))
                .show();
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
            return "You're offline. Reconnect to sync your subjects.";
        }
        if (rawError != null) {
            String lower = rawError.toLowerCase(Locale.US);
            if (lower.contains("not signed in") || lower.contains("unauthenticated")) {
                return "Your session expired. Sign in again to sync your subjects.";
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
        return "Couldn't complete that right now. Check your connection and try again.";
    }
}
