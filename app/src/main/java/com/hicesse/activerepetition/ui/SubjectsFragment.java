package com.hicesse.activerepetition.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.HashMap;
import java.util.List;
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
    private TextView txtEmpty;
    private SubjectIndexAdapter adapter;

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
        txtEmpty = view.findViewById(R.id.txtSubjectsFragEmpty);

        RecyclerView recycler = view.findViewById(R.id.recyclerSubjects);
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

        view.findViewById(R.id.btnAddSubject).setOnClickListener(v -> {
            MainActivity host = host();
            if (host != null) {
                SubjectDialogHelper.showSubjectDialog(requireContext(), host.getRepo(), null);
            }
        });

        onDataUpdated();
    }

    @Nullable
    private MainActivity host() {
        return getActivity() instanceof MainActivity ? (MainActivity) getActivity() : null;
    }

    @Override
    public void onDataUpdated() {
        if (!isAdded() || getView() == null) return;
        MainActivity host = host();
        if (host == null) return;

        List<Subject> subjects = host.getSubjects();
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

        txtEyebrow.setText("CARD BOX · " + subjects.size() + (subjects.size() == 1 ? " SUBJECT" : " SUBJECTS"));
        txtEmpty.setVisibility(subjects.isEmpty() ? View.VISIBLE : View.GONE);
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
                                    Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                                }
                            }
                        }))
                .show();
    }
}
