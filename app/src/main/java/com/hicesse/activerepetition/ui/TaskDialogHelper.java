package com.hicesse.activerepetition.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.List;

/**
 * XML-backed BottomSheetDialog for creating and editing study tasks.
 */
public final class TaskDialogHelper {

    private TaskDialogHelper() {}

    public static void showTaskDialog(
            @NonNull Context context,
            @NonNull FirestoreRepository repo,
            @NonNull List<Subject> subjects,
            @Nullable String fixedSubjectId,
            @Nullable StudyTask editingTask,
            @Nullable String defaultDateStr
    ) {
        if (subjects.isEmpty()) {
            Toast.makeText(context, "Create a subject first before adding tasks.", Toast.LENGTH_LONG).show();
            return;
        }

        BottomSheetDialog sheet = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_task, null);

        TextView txtTitle = view.findViewById(R.id.txtSheetTaskTitle);
        LinearLayout layoutSubjectPicker = view.findViewById(R.id.layoutSubjectPicker);
        Spinner subjectSpinner = view.findViewById(R.id.spinnerSheetSubject);
        TextInputLayout tilTitle = view.findViewById(R.id.tilSheetTaskTitle);
        TextInputEditText edtTitle = view.findViewById(R.id.edtSheetTaskTitle);
        TextInputEditText edtNotes = view.findViewById(R.id.edtSheetTaskNotes);
        MaterialButton btnPickDate = view.findViewById(R.id.btnSheetPickDate);
        MaterialButton btnToday = view.findViewById(R.id.btnSheetToday);
        MaterialButton btnSave = view.findViewById(R.id.btnSheetSaveTask);

        txtTitle.setText(editingTask == null ? "New study task" : "Edit study task");
        btnSave.setText(editingTask == null ? "Create Task" : "Save Changes");

        ArrayAdapter<Subject> adapter = new ArrayAdapter<>(
                context, android.R.layout.simple_spinner_dropdown_item, subjects);
        subjectSpinner.setAdapter(adapter);

        String preselectSubId = editingTask != null ? editingTask.getSubjectId() : fixedSubjectId;
        if (preselectSubId != null) {
            for (int i = 0; i < subjects.size(); i++) {
                if (preselectSubId.equals(subjects.get(i).getId())) {
                    subjectSpinner.setSelection(i);
                    break;
                }
            }
        }
        layoutSubjectPicker.setVisibility(
                (fixedSubjectId == null || editingTask != null) ? View.VISIBLE : View.GONE);

        if (editingTask != null) {
            if (editingTask.getTitle() != null) edtTitle.setText(editingTask.getTitle());
            if (editingTask.getNotes() != null) edtNotes.setText(editingTask.getNotes());
        }

        final String[] selectedDate = new String[] {
                editingTask != null && DateUtils.isValidDate(editingTask.getNextReview())
                        ? editingTask.getNextReview()
                        : (DateUtils.isValidDate(defaultDateStr)
                                ? defaultDateStr
                                : DateUtils.tomorrowStr(DateUtils.todayStr()))
        };

        btnPickDate.setText(DateUtils.formatDisplayDate(selectedDate[0]));
        btnPickDate.setOnClickListener(v -> {
            int[] ymd = DateUtils.parseYmd(selectedDate[0]);
            new DatePickerDialog(context, (picker, year, month, dayOfMonth) -> {
                selectedDate[0] = DateUtils.formatFromYmd(year, month, dayOfMonth);
                btnPickDate.setText(DateUtils.formatDisplayDate(selectedDate[0]));
            }, ymd[0], ymd[1], ymd[2]).show();
        });

        btnToday.setOnClickListener(v -> {
            selectedDate[0] = DateUtils.todayStr();
            btnPickDate.setText(DateUtils.formatDisplayDate(selectedDate[0]));
        });

        btnSave.setOnClickListener(v -> {
            String title = edtTitle.getText() != null ? edtTitle.getText().toString().trim() : "";
            String notes = edtNotes.getText() != null ? edtNotes.getText().toString().trim() : "";
            if (title.isEmpty()) {
                tilTitle.setError("Task title is required");
                return;
            }
            tilTitle.setError(null);

            String chosenSubjectId;
            if (fixedSubjectId != null && editingTask == null) {
                chosenSubjectId = fixedSubjectId;
            } else {
                Subject selected = (Subject) subjectSpinner.getSelectedItem();
                chosenSubjectId = selected != null ? selected.getId() : subjects.get(0).getId();
            }

            btnSave.setEnabled(false);
            if (editingTask == null) {
                repo.createTask(chosenSubjectId, title, notes, selectedDate[0],
                        new FirestoreRepository.Callback<StudyTask>() {
                            @Override
                            public void onSuccess(StudyTask data) {
                                sheet.dismiss();
                                Toast.makeText(context, "Task added to ledger.", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String errorMessage) {
                                btnSave.setEnabled(true);
                                Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
            } else {
                repo.updateTask(editingTask.getId(), chosenSubjectId, title, notes, selectedDate[0],
                        new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                sheet.dismiss();
                                Toast.makeText(context, "Task updated.", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String errorMessage) {
                                btnSave.setEnabled(true);
                                Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
            }
        });

        sheet.setContentView(view);
        sheet.show();
    }
}
