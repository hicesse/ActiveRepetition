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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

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
import com.google.firebase.auth.FirebaseUser;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.notification.ReminderPreferences;
import com.hicesse.activerepetition.notification.ReminderScheduler;

import java.util.Locale;

/**
 * Refined Swiss-Editorial Settings screen: clean preference rows + dedicated BottomSheets for edits.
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
                    Toast.makeText(requireContext(), "Notification permission is needed for reminders.", Toast.LENGTH_LONG).show();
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
        view.findViewById(R.id.rowChangePassword).setOnClickListener(v -> showChangePasswordSheet());
        view.findViewById(R.id.btnLogout).setOnClickListener(v -> {
            MainActivity h = host();
            if (h == null) return;
            ReminderPreferences.clearTaskSchedule(requireContext());
            ReminderScheduler.cancel(requireContext());
            h.getRepo().signOut();
            h.goToLogin();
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
                Toast.makeText(requireContext(), "Daily reminder turned off.", Toast.LENGTH_SHORT).show();
            }
        });

        layoutReminderTimeRow.setOnClickListener(v -> {
            if (!ReminderPreferences.isEnabled(requireContext())) return;
            int curH = ReminderPreferences.getHour(requireContext());
            int curM = ReminderPreferences.getMinute(requireContext());
            new TimePickerDialog(requireContext(), (view, selectedHour, selectedMinute) -> {
                ReminderPreferences.setTime(requireContext(), selectedHour, selectedMinute);
                String formatted = ReminderPreferences.formatTime(selectedHour, selectedMinute);
                txtReminderTime.setText(formatted);
                if (ReminderPreferences.isEnabled(requireContext())) {
                    ReminderScheduler.scheduleNext(requireContext());
                    Toast.makeText(requireContext(), "Daily reminder set for " + formatted, Toast.LENGTH_SHORT).show();
                }
            }, curH, curM, true).show();
        });
    }

    private void applyReminderTimeRowState(boolean enabled) {
        layoutReminderTimeRow.setEnabled(enabled);
        layoutReminderTimeRow.setClickable(enabled);
        layoutReminderTimeRow.setAlpha(enabled ? 1.0f : 0.42f);
        txtReminderTime.setTextColor(ContextCompat.getColor(
                requireContext(),
                enabled ? R.color.ar_primary : R.color.ar_text_muted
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
        Toast.makeText(requireContext(), "Daily reminder set for " + formatted, Toast.LENGTH_SHORT).show();
    }

    private void showAppearanceSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        View sheetView = LayoutInflater.from(requireContext()).inflate(R.layout.bottom_sheet_appearance, null);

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

        sheetView.findViewById(R.id.optThemeSystem).setOnClickListener(pick);
        sheetView.findViewById(R.id.optThemeLight).setOnClickListener(pick);
        sheetView.findViewById(R.id.optThemeDark).setOnClickListener(pick);

        sheet.setContentView(sheetView);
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
                    Toast.makeText(requireContext(), "Display name updated.", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(String errorMessage) {
                    if (!isAdded()) return;
                    btnSave.setEnabled(true);
                    Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                }
            });
        });

        sheet.setContentView(sheetView);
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
                    Toast.makeText(requireContext(), "Password updated.", Toast.LENGTH_SHORT).show();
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
        sheet.show();
    }

    private void confirmDeleteAccount() {
        MainActivity host = host();
        if (host == null) return;

        EditText passwordInput = new EditText(requireContext());
        passwordInput.setHint("Enter your password to confirm");
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        passwordInput.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(requireContext())
                .setTitle("Delete account")
                .setMessage("This permanently removes your account, subjects, and tasks. Enter your password to confirm.")
                .setView(passwordInput)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    String pwd = passwordInput.getText().toString();
                    if (pwd.isEmpty()) {
                        Toast.makeText(requireContext(), "Password is required.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    host.getRepo().deleteAccount(pwd, new FirestoreRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void data) {
                            if (!isAdded()) return;
                            ReminderPreferences.clearTaskSchedule(requireContext());
                            ReminderScheduler.cancel(requireContext());
                            Toast.makeText(requireContext(), "Account deleted.", Toast.LENGTH_SHORT).show();
                            host.goToLogin();
                        }

                        @Override
                        public void onError(String errorMessage) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .show();
    }
}
