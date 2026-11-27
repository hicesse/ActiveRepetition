package com.hicesse.activerepetition.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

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
 * Color-Accented Card Box listing all study cards inside a single Subject.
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
    private View layoutEmpty;
    private View layoutLoading;
    private TextView txtError;
    private LedgerRowAdapter adapter;
    private boolean hasLoadedTasks = false;

    private final List<Subject> allSubjects = new ArrayList<>();
    private final List<StudyTask> tasks = new ArrayList<>();

    private ListenerRegistration subjectsReg;
    private ListenerRegistration tasksReg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subject_tasks);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootSubjectTasks));
        WindowInsetsHelper.setStatusBarColor(this, R.color.ar_bg);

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
        layoutEmpty = findViewById(R.id.txtTasksEmpty);
        layoutLoading = findViewById(R.id.layoutSubjectTasksLoading);
        txtError = findViewById(R.id.txtSubjectTasksError);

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

        View.OnClickListener openAddCard = v -> {
            List<Subject> list = !allSubjects.isEmpty() ? allSubjects : buildFallbackSubjectList();
            TaskDialogHelper.showTaskDialog(this, repo, list, subjectId, null, DateUtils.todayStr());
        };
        findViewById(R.id.btnAddSubjectTask).setOnClickListener(openAddCard);
        findViewById(R.id.btnEmptyAddFirstCard).setOnClickListener(openAddCard);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!hasLoadedTasks && layoutLoading != null) {
            layoutLoading.setVisibility(View.VISIBLE);
        }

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
                hasLoadedTasks = true;
                if (layoutLoading != null) layoutLoading.setVisibility(View.GONE);
                if (txtError != null) txtError.setVisibility(View.GONE);
                tasks.clear();
                tasks.addAll(items);
                renderTasks();
            }

            @Override
            public void onError(String errorMessage) {
                if (layoutLoading != null) layoutLoading.setVisibility(View.GONE);
                if (txtError != null) {
                    txtError.setText(errorMessage != null ? errorMessage : "Unable to load cards.");
                    txtError.setVisibility(View.VISIBLE);
                }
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
        txtCount.setText(tasks.size() + (tasks.size() == 1 ? " card" : " cards"));
        layoutEmpty.setVisibility(tasks.isEmpty() ? View.VISIBLE : View.GONE);

        String today = DateUtils.todayStr();
        List<LedgerRowAdapter.RowItem> rows = new ArrayList<>();
        for (StudyTask task : tasks) {
            String next = task.getNextReview() != null ? task.getNextReview() : "";
            String statusLabel;
            int statusColor;
            String meta;
            if (next.compareTo(today) < 0) {
                statusLabel = "OVERDUE";
                statusColor = R.color.ar_accent;
                meta = HumanCopyFormatter.formatOverdueMeta(task, today) + " · " + HumanCopyFormatter.formatTaskMeta(task);
            } else if (next.equals(today)) {
                statusLabel = "DUE TODAY";
                statusColor = R.color.ar_primary_text;
                meta = HumanCopyFormatter.formatTaskMeta(task);
            } else {
                statusLabel = HumanCopyFormatter.formatShortDate(next, today).toUpperCase(Locale.US);
                statusColor = R.color.ar_text_muted;
                meta = HumanCopyFormatter.formatTaskMeta(task);
            }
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
                .setTitle("Delete card")
                .setMessage("Delete \"" + task.getTitle() + "\"?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        repo.deleteTask(task.getId(), new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                TaskDialogHelper.showStyledFeedback(SubjectTasksActivity.this, "Card deleted");
                            }

                            @Override
                            public void onError(String errorMessage) {
                                TaskDialogHelper.showStyledFeedback(SubjectTasksActivity.this, errorMessage);
                            }
                        }))
                .show();
    }
}
