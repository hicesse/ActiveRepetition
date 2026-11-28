package com.hicesse.activerepetition.ui;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.notification.ReminderPreferences;
import com.hicesse.activerepetition.notification.ReminderScheduler;
import com.hicesse.activerepetition.ui.auth.GoogleSignInHelper;

import java.util.Locale;

/**
 * The Card Catalog Settings screen: warm stationery cards + dedicated BottomSheets.
 */
public class SettingsFragment extends Fragment implements MainActivity.TabRefreshable {

    private TextView txtAvatar;
    private TextView txtDisplayName;
    private TextView txtEmail;
    private TextView txtAppearanceValue;
    private SwitchCompat switchDailyReminder;
    private LinearLayout layoutReminderTimeRow;
    private TextView txtReminderTime;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!isAdded()) return;
                if (granted) {
                    activateDailyReminder();
                } else {
                    switchDailyReminder.setChecked(false);
                    ReminderPreferences.setEnabled(requireContext(), false);
                    applyReminderTimeRowState(false);
                    TaskDialogHelper.showStyledFeedback(requireContext(), "Notification permission is needed for reminders.");
                }
            });

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        txtAvatar = view.findViewById(R.id.txtSettingsAvatar);
        txtDisplayName = view.findViewById(R.id.txtSettingsDisplayName);
        txtEmail = view.findViewById(R.id.txtSettingsEmail);
        txtAppearanceValue = view.findViewById(R.id.txtAppearanceValue);
        switchDailyReminder = view.findViewById(R.id.switchDailyReminder);
        layoutReminderTimeRow = view.findViewById(R.id.layoutReminderTimeRow);
        txtReminderTime = view.findViewById(R.id.txtReminderTime);

        // Clip rounded ripple masks cleanly on interactive cards and pills
        int[] roundedClickableIds = new int[] {
                R.id.btnEditDisplayName, R.id.rowAppearance,
                R.id.rowChangePassword, R.id.btnLogout, R.id.btnDeleteAccount
        };
        for (int id : roundedClickableIds) {
            View v = view.findViewById(id);
            if (v != null) v.setClipToOutline(true);
        }

        MainActivity host = host();
        if (host != null && host.getRepo().getCurrentUser() != null) {
            FirebaseUser user = host.getRepo().getCurrentUser();
            txtEmail.setText(user.getEmail() != null ? user.getEmail() : "");
        }

        txtAppearanceValue.setText(ThemePreferences.getShortLabel(
                ThemePreferences.getThemeMode(requireContext())));
        view.findViewById(R.id.rowAppearance).setOnClickListener(v -> showAppearanceSheet());

        setupReminderControls();

        view.findViewById(R.id.btnEditDisplayName).setOnClickListener(v -> showEditDisplayNameSheet());

        View securityLabel = view.findViewById(R.id.txtSecuritySectionLabel);
        View rowChangePassword = view.findViewById(R.id.rowChangePassword);
        boolean hasPasswordProvider = false;
        if (host != null && host.getRepo().getCurrentUser() != null) {
            for (UserInfo info : host.getRepo().getCurrentUser().getProviderData()) {
                if (EmailAuthProvider.PROVIDER_ID.equals(info.getProviderId())) {
                    hasPasswordProvider = true;
                    break;
                }
            }
        }
        if (hasPasswordProvider) {
            rowChangePassword.setOnClickListener(v -> showChangePasswordSheet());
        } else {
            if (securityLabel != null) securityLabel.setVisibility(View.GONE);
            if (rowChangePassword != null) rowChangePassword.setVisibility(View.GONE);
        }

        View btnLogout = view.findViewById(R.id.btnLogout);
        btnLogout.setOnClickListener(v -> {
            MainActivity h = host();
            if (h == null) return;
            btnLogout.setEnabled(false);
            ReminderPreferences.clearTaskSchedule(requireContext());
            ReminderScheduler.cancel(requireContext());
            h.getRepo().signOut();
            GoogleSignInHelper.clearCredentialState(h, () -> {
                if (!h.isFinishing() && !h.isDestroyed()) {
                    h.goToLogin();
                }
            });
        });
        view.findViewById(R.id.btnDeleteAccount).setOnClickListener(v -> confirmDeleteAccount());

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

        String name = host.getDisplayName();
        String email = host.getRepo().getCurrentUser() != null ? host.getRepo().getCurrentUser().getEmail() : "";
        txtAvatar.setText(computeInitials(name, email));
        txtDisplayName.setText(name != null && !name.trim().isEmpty() ? name.trim() : "Learner");
    }

    private String computeInitials(String name, String email) {
        if (name != null && !name.trim().isEmpty()) {
            String[] parts = name.trim().split("\\s+");
            if (parts.length >= 2) {
                return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase(Locale.US);
            }
            return name.trim().substring(0, Math.min(2, name.trim().length())).toUpperCase(Locale.US);
        }
        if (email != null && email.length() >= 2) {
            return email.substring(0, 2).toUpperCase(Locale.US);
        }
        return "AR";
    }

    private void setupReminderControls() {
        boolean enabled = ReminderPreferences.isEnabled(requireContext());
        int hour = ReminderPreferences.getHour(requireContext());
        int minute = ReminderPreferences.getMinute(requireContext());

        switchDailyReminder.setChecked(enabled);
        txtReminderTime.setText(ReminderPreferences.formatTime(hour, minute));
        applyReminderTimeRowState(enabled);

        switchDailyReminder.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                enableReminderWithPermissionCheck();
            } else {
                ReminderPreferences.setEnabled(requireContext(), false);
                ReminderScheduler.cancel(requireContext());
                applyReminderTimeRowState(false);
                TaskDialogHelper.showStyledFeedback(requireContext(), "Daily reminder turned off");
            }
        });

        layoutReminderTimeRow.setOnClickListener(v -> {
            if (!ReminderPreferences.isEnabled(requireContext())) return;
            int curH = ReminderPreferences.getHour(requireContext());
            int curM = ReminderPreferences.getMinute(requireContext());
            TimePickerDialog picker = new TimePickerDialog(
                    TaskDialogHelper.createEnglishPickerContext(requireContext()),
                    R.style.ThemeOverlay_AR_PickerDialog,
                    (view, selectedHour, selectedMinute) -> {
                        ReminderPreferences.setTime(requireContext(), selectedHour, selectedMinute);
                        String formatted = ReminderPreferences.formatTime(selectedHour, selectedMinute);
                        txtReminderTime.setText(formatted);
                        if (ReminderPreferences.isEnabled(requireContext())) {
                            ReminderScheduler.scheduleNext(requireContext());
                            TaskDialogHelper.showStyledFeedback(requireContext(), "Daily reminder set for " + formatted);
                        }
                    },
                    curH,
                    curM,
                    true
            );
            TaskDialogHelper.stylePickerDialog(requireContext(), picker);
            picker.show();
        });
    }

    private void applyReminderTimeRowState(boolean enabled) {
        layoutReminderTimeRow.setEnabled(enabled);
        layoutReminderTimeRow.setClickable(enabled);
        layoutReminderTimeRow.setAlpha(enabled ? 1.0f : 0.45f);
        txtReminderTime.setTextColor(ContextCompat.getColor(
                requireContext(),
                enabled ? R.color.ar_streak_fg : R.color.ar_text_muted
        ));
    }

    private void enableReminderWithPermissionCheck() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        activateDailyReminder();
    }

    private void activateDailyReminder() {
        ReminderPreferences.setEnabled(requireContext(), true);
        ReminderScheduler.scheduleNext(requireContext());
        applyReminderTimeRowState(true);
        String formatted = ReminderPreferences.formatTime(
                ReminderPreferences.getHour(requireContext()),
                ReminderPreferences.getMinute(requireContext())
        );
        TaskDialogHelper.showStyledFeedback(requireContext(), "Daily reminder set for " + formatted);
    }

    private void showAppearanceSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        View sheetView = LayoutInflater.from(requireContext()).inflate(R.layout.bottom_sheet_appearance, null);

        View optSystem = sheetView.findViewById(R.id.optThemeSystem);
        View optLight = sheetView.findViewById(R.id.optThemeLight);
        View optDark = sheetView.findViewById(R.id.optThemeDark);
        optSystem.setClipToOutline(true);
        optLight.setClipToOutline(true);
        optDark.setClipToOutline(true);

        int current = ThemePreferences.getThemeMode(requireContext());
        sheetView.findViewById(R.id.chkThemeSystem).setVisibility(
                current == ThemePreferences.MODE_SYSTEM ? View.VISIBLE : View.INVISIBLE);
        sheetView.findViewById(R.id.chkThemeLight).setVisibility(
                current == ThemePreferences.MODE_LIGHT ? View.VISIBLE : View.INVISIBLE);
        sheetView.findViewById(R.id.chkThemeDark).setVisibility(
                current == ThemePreferences.MODE_DARK ? View.VISIBLE : View.INVISIBLE);

        View.OnClickListener pick = v -> {
            int chosen = ThemePreferences.MODE_SYSTEM;
            if (v.getId() == R.id.optThemeLight) {
                chosen = ThemePreferences.MODE_LIGHT;
            } else if (v.getId() == R.id.optThemeDark) {
                chosen = ThemePreferences.MODE_DARK;
            }
            sheet.dismiss();
            if (chosen != current) {
                txtAppearanceValue.setText(ThemePreferences.getShortLabel(chosen));
                ThemePreferences.setThemeMode(requireContext(), chosen);
            }
        };

        optSystem.setOnClickListener(pick);
        optLight.setOnClickListener(pick);
        optDark.setOnClickListener(pick);

        sheet.setContentView(sheetView);
        TaskDialogHelper.expandBottomSheet(sheet);
        sheet.show();
    }

    private void showEditDisplayNameSheet() {
        MainActivity host = host();
        if (host == null) return;

        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        View sheetView = LayoutInflater.from(requireContext()).inflate(R.layout.bottom_sheet_display_name, null);
        TextInputLayout til = sheetView.findViewById(R.id.tilSheetDisplayName);
        TextInputEditText edt = sheetView.findViewById(R.id.edtSheetDisplayName);
        MaterialButton btnSave = sheetView.findViewById(R.id.btnSheetSaveDisplayName);

        if (host.getDisplayName() != null) {
            edt.setText(host.getDisplayName());
            edt.setSelection(host.getDisplayName().length());
        }

        btnSave.setOnClickListener(v -> {
            String name = edt.getText() != null ? edt.getText().toString().trim() : "";
            if (name.isEmpty()) {
                til.setError("Display name cannot be empty");
                return;
            }
            til.setError(null);
            btnSave.setEnabled(false);
            host.getRepo().updateDisplayName(name, new FirestoreRepository.Callback<Void>() {
                @Override
                public void onSuccess(Void data) {
                    if (!isAdded()) return;
                    sheet.dismiss();
                    host.refreshDisplayName();
                    TaskDialogHelper.showStyledFeedback(requireContext(), "Display name updated");
                }

                @Override
                public void onError(String errorMessage) {
                    if (!isAdded()) return;
                    btnSave.setEnabled(true);
                    til.setError(errorMessage);
                }
            });
        });

        sheet.setContentView(sheetView);
        TaskDialogHelper.expandBottomSheet(sheet);
        sheet.show();
    }

    private void showChangePasswordSheet() {
        MainActivity host = host();
        if (host == null) return;

        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        View sheetView = LayoutInflater.from(requireContext()).inflate(R.layout.bottom_sheet_password, null);
        TextInputLayout tilCurrent = sheetView.findViewById(R.id.tilSheetCurrentPwd);
        TextInputLayout tilNew = sheetView.findViewById(R.id.tilSheetNewPwd);
        TextInputEditText edtCurrent = sheetView.findViewById(R.id.edtSheetCurrentPwd);
        TextInputEditText edtNew = sheetView.findViewById(R.id.edtSheetNewPwd);
        MaterialButton btnUpdate = sheetView.findViewById(R.id.btnSheetUpdatePwd);

        btnUpdate.setOnClickListener(v -> {
            String current = edtCurrent.getText() != null ? edtCurrent.getText().toString() : "";
            String next = edtNew.getText() != null ? edtNew.getText().toString() : "";
            tilCurrent.setError(null);
            tilNew.setError(null);

            if (current.isEmpty()) {
                tilCurrent.setError("Current password is required");
                return;
            }
            if (next.length() < 6) {
                tilNew.setError("New password must be at least 6 characters");
                return;
            }

            btnUpdate.setEnabled(false);
            host.getRepo().changePassword(current, next, new FirestoreRepository.Callback<Void>() {
                @Override
                public void onSuccess(Void data) {
                    if (!isAdded()) return;
                    sheet.dismiss();
                    TaskDialogHelper.showStyledFeedback(requireContext(), "Password updated");
                }

                @Override
                public void onError(String errorMessage) {
                    if (!isAdded()) return;
                    btnUpdate.setEnabled(true);
                    tilCurrent.setError(errorMessage);
                }
            });
        });

        sheet.setContentView(sheetView);
        TaskDialogHelper.expandBottomSheet(sheet);
        sheet.show();
    }

    private void confirmDeleteAccount() {
        MainActivity host = host();
        if (host == null) return;

        float d = getResources().getDisplayMetrics().density;
        FrameLayout wrapper = new FrameLayout(requireContext());
        int padH = (int) (20 * d);
        int padTop = (int) (12 * d);
        wrapper.setPadding(padH, padTop, padH, 0);

        TextInputLayout til = new TextInputLayout(
                new android.view.ContextThemeWrapper(requireContext(), R.style.Widget_AR_TextInput));
        til.setHint("Password");
        til.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText passwordInput = new TextInputEditText(til.getContext());
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        til.addView(passwordInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        wrapper.addView(til);

        new AlertDialog.Builder(requireContext())
                .setTitle("Delete account")
                .setMessage("This permanently removes your account, subjects, and cards. Enter your password to confirm.")
                .setView(wrapper)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    String pwd = passwordInput.getText() != null ? passwordInput.getText().toString() : "";
                    if (pwd.isEmpty()) {
                        TaskDialogHelper.showStyledFeedback(requireContext(), "Password is required.");
                        return;
                    }
                    host.getRepo().deleteAccount(pwd, new FirestoreRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void data) {
                            if (!isAdded()) return;
                            ReminderPreferences.clearTaskSchedule(requireContext());
                            ReminderScheduler.cancel(requireContext());
                            TaskDialogHelper.showStyledFeedback(requireContext(), "Account deleted");
                            host.goToLogin();
                        }

                        @Override
                        public void onError(String errorMessage) {
                            if (!isAdded()) return;
                            TaskDialogHelper.showStyledFeedback(requireContext(), errorMessage);
                        }
                    });
                })
                .show();
    }
}
