package com.hicesse.activerepetition.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.List;
import java.util.Locale;

/**
 * XML-backed BottomSheetDialog for creating and editing study cards.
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
            showStyledFeedback(context, "Create a subject first before adding cards.");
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

        txtTitle.setText(editingTask == null ? "New card" : "Edit card");
        btnSave.setText(editingTask == null ? "Add Card" : "Save Changes");

        ArrayAdapter<Subject> adapter = new ArrayAdapter<>(
                context, R.layout.item_spinner_subject, subjects);
        adapter.setDropDownViewResource(R.layout.item_spinner_subject);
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
            Context pickerCtx = createEnglishPickerContext(context);
            DatePickerDialog picker = new DatePickerDialog(
                    pickerCtx,
                    R.style.ThemeOverlay_AR_PickerDialog,
                    (p, year, month, dayOfMonth) -> {
                        selectedDate[0] = DateUtils.formatFromYmd(year, month, dayOfMonth);
                        btnPickDate.setText(DateUtils.formatDisplayDate(selectedDate[0]));
                    },
                    ymd[0],
                    ymd[1],
                    ymd[2]
            );
            stylePickerDialog(context, picker);
            picker.show();
        });

        btnToday.setOnClickListener(v -> {
            selectedDate[0] = DateUtils.todayStr();
            btnPickDate.setText(DateUtils.formatDisplayDate(selectedDate[0]));
        });

        btnSave.setOnClickListener(v -> {
            String title = edtTitle.getText() != null ? edtTitle.getText().toString().trim() : "";
            String notes = edtNotes.getText() != null ? edtNotes.getText().toString().trim() : "";
            if (title.isEmpty()) {
                tilTitle.setError("Card title is required");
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
                                showStyledFeedback(context, "Card added");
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
                                showStyledFeedback(context, "Card updated");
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

    /**
     * Wraps an Activity context with an English Configuration override while preserving its
     * window token so platform Date/TimePickerDialogs always match the app's English copy.
     */
    @NonNull
    public static Context createEnglishPickerContext(@NonNull Context context) {
        Locale.setDefault(Locale.US);
        ContextThemeWrapper wrapped = new ContextThemeWrapper(context, R.style.Theme_ActiveRepetition);
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.US);
        wrapped.applyOverrideConfiguration(config);
        return wrapped;
    }

    /**
     * Reinforces Card Catalog button contrast (ar_primary_text), header text contrast
     * (ar_on_primary on ar_primary), and DM Sans typography on Date/TimePickerDialogs.
     */
    public static void stylePickerDialog(@NonNull Context context, @NonNull AlertDialog dialog) {
        dialog.setOnShowListener(d -> {
            int btnColor = ContextCompat.getColor(context, R.color.ar_primary_text);
            int onPrimary = ContextCompat.getColor(context, R.color.ar_on_primary);
            Typeface dmMedium = ResourcesCompat.getFont(context, R.font.dm_sans_medium);
            Button pos = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            Button neg = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
            if (pos != null) {
                pos.setText("OK");
                pos.setAllCaps(false);
                pos.setTextColor(btnColor);
                if (dmMedium != null) pos.setTypeface(dmMedium);
            }
            if (neg != null) {
                neg.setText("Cancel");
                neg.setAllCaps(false);
                neg.setTextColor(btnColor);
                if (dmMedium != null) neg.setTypeface(dmMedium);
            }

            // Guarantee >= 4.5:1 ar_on_primary ink on the ar_primary header across OEM skins
            String[] headerIds = new String[] {
                    "date_picker_header_year", "date_picker_header_date",
                    "hours", "separator", "minutes", "am_label", "pm_label"
            };
            android.content.res.Resources sysRes = context.getResources();
            for (String idName : headerIds) {
                int resId = sysRes.getIdentifier(idName, "id", "android");
                if (resId != 0) {
                    View v = dialog.findViewById(resId);
                    if (v instanceof TextView) {
                        ((TextView) v).setTextColor(onPrimary);
                    }
                }
            }
        });
    }

    public static void showStyledFeedback(@NonNull Context context, @NonNull String message) {
        Activity activity = findActivity(context);
        if (activity == null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            return;
        }
        View root = activity.findViewById(android.R.id.content);
        if (root == null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            return;
        }
        Snackbar bar = Snackbar.make(root, message, Snackbar.LENGTH_SHORT);
        bar.setBackgroundTint(ContextCompat.getColor(activity, R.color.ar_text_primary));
        bar.setTextColor(ContextCompat.getColor(activity, R.color.ar_on_ink));
        View dock = activity.findViewById(R.id.floatingNavDock);
        if (dock != null && dock.getVisibility() == View.VISIBLE) {
            bar.setAnchorView(dock);
        }
        bar.show();
    }

    @Nullable
    private static Activity findActivity(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) return (Activity) current;
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }
}
