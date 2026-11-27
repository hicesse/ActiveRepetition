package com.hicesse.activerepetition.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Color-Accented Ledger for tasks inside a single Subject.
 */
public class SubjectTasksActivity extends AppCompatActivity {

    public static final String EXTRA_SUBJECT_ID = "subject_id";
    public static final String EXTRA_SUBJECT_TITLE = "subject_title";
    public static final String EXTRA_SUBJECT_DESC = "subject_desc";
    public static final String EXTRA_SUBJECT_COLOR = "subject_color";

    private FirestoreRepository repo;
    private String subjectId;
    private String subjectTitle;
    private String subjectColor;

    private TextView txtCount;
    private TextView txtEmpty;
    private LedgerRowAdapter adapter;

    private final List<Subject> allSubjects = new ArrayList<>();
    private final List<StudyTask> tasks = new ArrayList<>();

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subject_tasks);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootSubjectTasks));

        subjectId = getIntent().getStringExtra(EXTRA_SUBJECT_ID);
        subjectTitle = getIntent().getStringExtra(EXTRA_SUBJECT_TITLE);
        String subjectDesc = getIntent().getStringExtra(EXTRA_SUBJECT_DESC);
        subjectColor = getIntent().getStringExtra(EXTRA_SUBJECT_COLOR);

        if (subjectId == null) {
            finish();
            return;
        }

        repo = new FirestoreRepository();

        View topBand = findViewById(R.id.viewSubjectTopBand);
        topBand.setBackgroundColor(ColorUtils.resolveAccentColor(
                this, subjectColor, ContextCompat.getColor(this, R.color.ar_primary)));

        findViewById(R.id.btnSubjectTasksBack).setOnClickListener(v -> finish());
        TextView txtTitle = findViewById(R.id.txtSubjectTasksTitle);
        txtTitle.setText(subjectTitle != null ? subjectTitle : "Subject");

        txtCount = findViewById(R.id.txtSubjectTaskCount);
        TextView desc = findViewById(R.id.txtSubjectHeaderDesc);
        txtEmpty = findViewById(R.id.txtTasksEmpty);

        if (subjectDesc != null && !subjectDesc.trim().isEmpty()) {
            desc.setVisibility(View.VISIBLE);
            desc.setText(subjectDesc);
        }

        RecyclerView recycler = findViewById(R.id.recyclerSubjectTasks);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new LedgerRowAdapter(new LedgerRowAdapter.TaskActionListener() {
            @Override
            public void onEditTask(StudyTask task) {
                List<Subject> list = !allSubjects.isEmpty() ? allSubjects : buildFallbackSubjectList();
                TaskDialogHelper.showTaskDialog(SubjectTasksActivity.this, repo, list, subjectId, task, task.getNextReview());
            }

            @Override
            public void onDeleteTask(StudyTask task) {
                confirmDeleteTask(task);
            }
        });
        recycler.setAdapter(adapter);

        findViewById(R.id.fabAddTask).setOnClickListener(v -> {
            List<Subject> list = !allSubjects.isEmpty() ? allSubjects : buildFallbackSubjectList();
            TaskDialogHelper.showTaskDialog(this, repo, list, subjectId, null, DateUtils.todayStr());
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                allSubjects.clear();
                allSubjects.addAll(items);
            }

            @Override
            public void onError(String errorMessage) {
                // Non-fatal
            }
        });

        tasksReg = repo.listenTasksForSubject(subjectId, new FirestoreRepository.ListListener<StudyTask>() {
            @Override
            public void onUpdate(List<StudyTask> items) {
                tasks.clear();
                tasks.addAll(items);
                renderTasks();
            }

            @Override
            public void onError(String errorMessage) {
                Toast.makeText(SubjectTasksActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (subjectsReg != null) { subjectsReg.remove(); subjectsReg = null; }
        if (tasksReg != null) { tasksReg.remove(); tasksReg = null; }
    }

    private List<Subject> buildFallbackSubjectList() {
        List<Subject> fallback = new ArrayList<>();
        fallback.add(new Subject(subjectId, subjectTitle, null, subjectColor, 0L));
        return fallback;
    }

    private void renderTasks() {
        txtCount.setText(tasks.size() + (tasks.size() == 1 ? " TASK" : " TASKS"));
        txtEmpty.setVisibility(tasks.isEmpty() ? View.VISIBLE : View.GONE);

        String today = DateUtils.todayStr();
        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (StudyTask task : tasks) {
            String next = task.getNextReview() != null ? task.getNextReview() : "";
            String statusLabel;
            int statusColor;
            if (next.compareTo(today) < 0) {
                statusLabel = "OVERDUE";
                statusColor = R.color.ar_accent;
            } else if (next.equals(today)) {
                statusLabel = "DUE TODAY";
                statusColor = R.color.ar_primary;
            } else {
                statusLabel = "UPCOMING";
                statusColor = R.color.ar_text_muted;
            }
            String meta = String.format(Locale.US, "Next %s · %dd · EF %.2f · %dr",
                    next, task.getIntervalDays(), task.getEaseFactor(), task.getRepetitions());
            rows.add(new LedgerRowAdapter.RowItem(
                    subjectTitle != null ? subjectTitle : "SUBJECT",
                    subjectColor,
                    statusLabel,
                    statusColor,
                    task.getTitle(),
                    task.getNotes(),
                    meta,
                    task
            ));
        }
        adapter.submitList(rows);
    }

    private void confirmDeleteTask(StudyTask task) {
        new AlertDialog.Builder(this)
                .setTitle("Delete task")
                .setMessage("Delete \"" + task.getTitle() + "\"?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        repo.deleteTask(task.getId(), new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                Toast.makeText(SubjectTasksActivity.this, "Task deleted.", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String errorMessage) {
                                Toast.makeText(SubjectTasksActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        }))
                .show();
    }
}
