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
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Swiss Editorial Numbered Subject Index.
 */
public class SubjectsFragment extends Fragment implements MainActivity.TabRefreshable {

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

        view.findViewById(R.id.fabAddSubject).setOnClickListener(v -> {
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
        Map<String, Integer> countMap = new HashMap<>();
        for (StudyTask t : host.getAllTasks()) {
            if (t.getSubjectId() == null) continue;
            Integer c = countMap.get(t.getSubjectId());
            countMap.put(t.getSubjectId(), c == null ? 1 : c + 1);
        }

        txtEyebrow.setText("INDEX · " + subjects.size() + (subjects.size() == 1 ? " TOPIC" : " TOPICS"));
        txtEmpty.setVisibility(subjects.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.submitData(subjects, countMap);
    }

    private void confirmDeleteSubject(MainActivity host, Subject sub) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete subject")
                .setMessage("Delete \"" + sub.getTitle() + "\" and all of its tasks?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        host.getRepo().deleteSubjectCascade(sub.getId(), new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (isAdded()) {
                                    Toast.makeText(requireContext(), "Subject deleted.", Toast.LENGTH_SHORT).show();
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
