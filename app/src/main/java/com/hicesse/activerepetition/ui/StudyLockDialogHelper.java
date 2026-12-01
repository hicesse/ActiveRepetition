package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.lock.AppLockSessionTracker;
import com.hicesse.activerepetition.lock.StudyLockPolicy;
import com.hicesse.activerepetition.lock.StudyLockPreferences;

/**
 * BottomSheet form for configuring optional local Study Lock.
 * Combines Password Input, Text Input, Spinner selection, MaterialCheckBox, and MaterialButton.
 */
public final class StudyLockDialogHelper {

    public interface OnChanged {
        void onLockStateChanged(boolean enabled);
    }

    private StudyLockDialogHelper() {}

    public static void show(
            @NonNull Context context,
            @NonNull String uid,
            @NonNull OnChanged onChanged
    ) {
        BottomSheetDialog sheet = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_study_lock, null);

        boolean currentlyEnabled = StudyLockPreferences.isEnabled(context, uid);

        TextView txtTitle = view.findViewById(R.id.txtSheetStudyLockTitle);
        TextInputLayout tilCurrent = view.findViewById(R.id.tilStudyLockCurrentPasscode);
        TextInputEditText edtCurrent = view.findViewById(R.id.edtStudyLockCurrentPasscode);
        TextInputLayout tilPasscode = view.findViewById(R.id.tilStudyLockPasscode);
        TextInputEditText edtPasscode = view.findViewById(R.id.edtStudyLockPasscode);
        TextInputEditText edtHint = view.findViewById(R.id.edtStudyLockHint);
        Spinner spinnerTimeout = view.findViewById(R.id.spinnerStudyLockTimeout);
        MaterialCheckBox chkShowHint = view.findViewById(R.id.chkStudyLockShowHint);
        MaterialButton btnSave = view.findViewById(R.id.btnSaveStudyLock);
        MaterialButton btnRemove = view.findViewById(R.id.btnRemoveStudyLock);

        String[] timeoutLabels = new String[] {
                context.getString(R.string.study_lock_timeout_immediate),
                context.getString(R.string.study_lock_timeout_1_min),
                context.getString(R.string.study_lock_timeout_5_min)
        };
        ArrayAdapter<String> timeoutAdapter = new ArrayAdapter<>(
                context, R.layout.item_spinner_subject, timeoutLabels);
        timeoutAdapter.setDropDownViewResource(R.layout.item_spinner_subject);
        spinnerTimeout.setAdapter(timeoutAdapter);

        if (currentlyEnabled) {
            txtTitle.setText(R.string.study_lock_sheet_title_manage);
            tilCurrent.setVisibility(View.VISIBLE);
            tilPasscode.setHint(context.getString(R.string.study_lock_new_passcode_hint));
            edtHint.setText(StudyLockPreferences.getHint(context, uid));
            chkShowHint.setChecked(StudyLockPreferences.shouldShowHintOnLockScreen(context, uid));
            int storedTimeout = StudyLockPreferences.getTimeoutMinutes(context, uid);
            spinnerTimeout.setSelection(StudyLockPolicy.timeoutIndexForMinutes(storedTimeout));
            btnSave.setText(R.string.study_lock_action_save);
            btnRemove.setVisibility(View.VISIBLE);
        } else {
            txtTitle.setText(R.string.study_lock_sheet_title_enable);
            tilCurrent.setVisibility(View.GONE);
            tilPasscode.setHint(context.getString(R.string.study_lock_passcode_hint));
            chkShowHint.setChecked(true);
            spinnerTimeout.setSelection(StudyLockPolicy.timeoutIndexForMinutes(StudyLockPolicy.TIMEOUT_ONE_MINUTE));
            btnSave.setText(R.string.study_lock_action_enable);
            btnRemove.setVisibility(View.GONE);
        }

        btnSave.setOnClickListener(v -> {
            tilCurrent.setError(null);
            tilPasscode.setError(null);

            String currentPass = edtCurrent.getText() != null ? edtCurrent.getText().toString() : "";
            String newPass = edtPasscode.getText() != null ? edtPasscode.getText().toString() : "";
            String hint = edtHint.getText() != null ? edtHint.getText().toString().trim() : "";
            boolean showHint = chkShowHint.isChecked();
            int selectedPos = spinnerTimeout.getSelectedItemPosition();
            int timeoutMinutes = (selectedPos >= 0 && selectedPos < StudyLockPolicy.TIMEOUT_OPTIONS_MINUTES.length)
                    ? StudyLockPolicy.TIMEOUT_OPTIONS_MINUTES[selectedPos]
                    : StudyLockPolicy.TIMEOUT_ONE_MINUTE;

            if (currentlyEnabled) {
                if (currentPass.isEmpty()) {
                    tilCurrent.setError(context.getString(R.string.study_lock_error_current_required));
                    return;
                }
                if (!StudyLockPreferences.verifyPasscode(context, uid, currentPass)) {
                    tilCurrent.setError(context.getString(R.string.study_lock_error_current_wrong));
                    return;
                }
                if (!newPass.isEmpty()) {
                    String passErr = mapValidationError(context, StudyLockPolicy.validatePasscode(newPass));
                    if (passErr != null) {
                        tilPasscode.setError(passErr);
                        return;
                    }
                    StudyLockPreferences.enableLock(context, uid, newPass, hint, showHint, timeoutMinutes);
                } else {
                    StudyLockPreferences.updateLockOptions(context, uid, hint, showHint, timeoutMinutes);
                }
                AppLockSessionTracker.markSessionUnlocked();
                sheet.dismiss();
                onChanged.onLockStateChanged(true);
                TaskDialogHelper.showStyledFeedback(context, context.getString(R.string.study_lock_feedback_updated));
            } else {
                String passErr = mapValidationError(context, StudyLockPolicy.validatePasscode(newPass));
                if (passErr != null) {
                    tilPasscode.setError(passErr);
                    return;
                }
                StudyLockPreferences.enableLock(context, uid, newPass, hint, showHint, timeoutMinutes);
                AppLockSessionTracker.markSessionUnlocked();
                sheet.dismiss();
                onChanged.onLockStateChanged(true);
                TaskDialogHelper.showStyledFeedback(context, context.getString(R.string.study_lock_feedback_enabled));
            }
        });

        btnRemove.setOnClickListener(v -> {
            tilCurrent.setError(null);
            tilPasscode.setError(null);

            String currentPass = edtCurrent.getText() != null ? edtCurrent.getText().toString() : "";
            if (currentPass.isEmpty()) {
                tilCurrent.setError(context.getString(R.string.study_lock_error_current_required));
                return;
            }
            if (!StudyLockPreferences.verifyPasscode(context, uid, currentPass)) {
                tilCurrent.setError(context.getString(R.string.study_lock_error_current_wrong));
                return;
            }

            StudyLockPreferences.clear(context);
            AppLockSessionTracker.resetSession();
            sheet.dismiss();
            onChanged.onLockStateChanged(false);
            TaskDialogHelper.showStyledFeedback(context, context.getString(R.string.study_lock_feedback_removed));
        });

        sheet.setContentView(view);
        TaskDialogHelper.expandBottomSheet(sheet);
        sheet.show();
    }

    private static String mapValidationError(
            @NonNull Context context,
            @NonNull StudyLockPolicy.ValidationError error
    ) {
        switch (error) {
            case EMPTY:
                return context.getString(R.string.study_lock_error_empty);
            case TOO_SHORT:
                return context.getString(R.string.study_lock_error_too_short);
            case TOO_LONG:
                return context.getString(R.string.study_lock_error_too_long);
            case NONE:
            default:
                return null;
        }
    }
}
