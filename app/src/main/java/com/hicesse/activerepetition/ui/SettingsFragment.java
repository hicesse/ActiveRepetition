package com.hicesse.activerepetition.ui;

import android.Manifest;
import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.os.LocaleListCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ChatCachePreferences;
import com.hicesse.activerepetition.ai.ChatCacheStore;
import com.hicesse.activerepetition.ai.ChatRetentionPolicy;
import com.hicesse.activerepetition.data.CardImageStore;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.CsvCardCodec;
import com.hicesse.activerepetition.lock.AppLockSessionTracker;
import com.hicesse.activerepetition.lock.StudyLockPreferences;
import com.hicesse.activerepetition.notification.ReminderPreferences;
import com.hicesse.activerepetition.widget.DueCardsWidgetProvider;
import com.hicesse.activerepetition.notification.ReminderScheduler;
import com.hicesse.activerepetition.ui.auth.GoogleSignInHelper;
import com.hicesse.activerepetition.ui.onboarding.OnboardingPreferences;

import java.util.Locale;

/**
 * The Card Catalog Settings screen: warm stationery cards + dedicated BottomSheets.
 */
public class SettingsFragment extends Fragment implements MainActivity.TabRefreshable {

    private static final String TAG_ACCOUNT_DELETION = "AccountDeletion";

    private TextView txtAvatar;
    private TextView txtDisplayName;
    private TextView txtEmail;
    private TextView txtAppearanceValue;
    private TextView txtLanguageValue;
    private TextView txtStudyLockValue;
    private TextView txtChatCacheSummary;
    private TextView txtChatCacheRetentionValue;
    private TextView txtClearChatCacheTitle;
    private TextView txtClearChatCacheAction;
    private SwitchCompat switchDailyReminder;
    private LinearLayout layoutReminderTimeRow;
    private TextView txtReminderTime;
    private View btnDeleteAccount;

    private boolean isDeletingAccount = false;
    @Nullable
    private CancellationSignal deleteCancellationSignal;
    @Nullable
    private AlertDialog deleteProgressDialog;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!isAdded()) return;
                if (granted) {
                    activateDailyReminder();
                } else {
                    switchDailyReminder.setChecked(false);
                    ReminderPreferences.setEnabled(requireContext(), false);
                    applyReminderTimeRowState(false);
                    TaskDialogHelper.showStyledFeedback(
                            requireContext(),
                            getString(R.string.settings_reminder_perm_needed));
                }
            });

    private final ActivityResultLauncher<Intent> exportCsvLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (!isAdded()) return;
                MainActivity h = host();
                if (h == null || result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
                    return;
                }
                Uri uri = result.getData().getData();
                if (uri == null) return;
                CsvTransferHelper.exportToUriAsync(
                        requireContext(),
                        uri,
                        h.getAllTasks(),
                        h.getSubjects(),
                        new FirestoreRepository.Callback<Integer>() {
                            @Override
                            public void onSuccess(Integer count) {
                                if (!isAdded()) return;
                                int n = count != null ? count : 0;
                                String msg = n == 1
                                        ? getString(R.string.csv_exported_one_feedback)
                                        : getString(R.string.csv_exported_feedback, n);
                                TaskDialogHelper.showStyledFeedback(requireContext(), msg);
                            }

                            @Override
                            public void onError(String errorMessage) {
                                if (!isAdded()) return;
                                TaskDialogHelper.showStyledFeedback(
                                        requireContext(),
                                        getString(R.string.csv_export_failed, errorMessage)
                                );
                            }
                        }
                );
            });

    private final ActivityResultLauncher<Intent> importCsvLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (!isAdded()) return;
                MainActivity h = host();
                if (h == null || result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
                    return;
                }
                Uri uri = result.getData().getData();
                if (uri == null) return;
                CsvTransferHelper.readAndParseImportUriAsync(
                        requireContext(),
                        uri,
                        null,
                        new FirestoreRepository.Callback<CsvCardCodec.ParseResult>() {
                            @Override
                            public void onSuccess(CsvCardCodec.ParseResult parseResult) {
                                if (!isAdded()) return;
                                MainActivity currentHost = host();
                                if (currentHost == null) return;
                                CsvTransferHelper.showImportPreviewDialog(
                                        requireContext(),
                                        parseResult,
                                        currentHost.getSubjects(),
                                        null,
                                        () -> commitCsvImport(parseResult)
                                );
                            }

                            @Override
                            public void onError(String errorMessage) {
                                if (!isAdded()) return;
                                TaskDialogHelper.showStyledFeedback(
                                        requireContext(),
                                        getString(R.string.csv_import_failed, errorMessage)
                                );
                            }
                        }
                );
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
        txtLanguageValue = view.findViewById(R.id.txtLanguageValue);
        txtStudyLockValue = view.findViewById(R.id.txtStudyLockValue);
        txtChatCacheSummary = view.findViewById(R.id.txtChatCacheSummary);
        txtChatCacheRetentionValue = view.findViewById(R.id.txtChatCacheRetentionValue);
        txtClearChatCacheTitle = view.findViewById(R.id.txtClearChatCacheTitle);
        txtClearChatCacheAction = view.findViewById(R.id.txtClearChatCacheAction);
        switchDailyReminder = view.findViewById(R.id.switchDailyReminder);
        layoutReminderTimeRow = view.findViewById(R.id.layoutReminderTimeRow);
        txtReminderTime = view.findViewById(R.id.txtReminderTime);
        btnDeleteAccount = view.findViewById(R.id.btnDeleteAccount);

        // Clip rounded ripple masks cleanly on interactive cards and pills
        int[] roundedClickableIds = new int[] {
                R.id.btnEditDisplayName, R.id.rowAppearance, R.id.rowLanguage, R.id.rowStudyLock,
                R.id.rowReplayGuide, R.id.cardChatCacheContainer, R.id.cardCsvTransferContainer,
                R.id.btnLogout, R.id.btnDeleteAccount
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
                requireContext(),
                ThemePreferences.getThemeMode(requireContext())));
        view.findViewById(R.id.rowAppearance).setOnClickListener(v -> showAppearanceSheet());

        updateLanguageBadge();
        view.findViewById(R.id.rowLanguage).setOnClickListener(v -> showLanguageSheet());

        setupReminderControls();

        updateStudyLockBadge();
        view.findViewById(R.id.rowStudyLock).setOnClickListener(v -> {
            MainActivity h = host();
            if (h == null || isDeletingAccount) return;
            String uid = h.getRepo().getCurrentUid();
            if (uid == null) return;
            StudyLockDialogHelper.show(requireContext(), uid, enabled -> updateStudyLockBadge());
        });

        view.findViewById(R.id.rowReplayGuide).setOnClickListener(v -> {
            MainActivity h = host();
            if (h != null && !isDeletingAccount) {
                h.replayOnboardingGuide();
            }
        });

        view.findViewById(R.id.rowChatCacheRetention).setOnClickListener(v -> {
            MainActivity h = host();
            if (h == null || isDeletingAccount) return;
            String uid = h.getRepo().getCurrentUid();
            ChatCacheSheetHelper.showRetentionSheet(requireContext(), uid, retentionDays -> {
                if (!isAdded()) return;
                updateChatCacheSection();
                String label = ChatCacheSheetHelper.formatShortLabel(requireContext(), retentionDays);
                TaskDialogHelper.showStyledFeedback(
                        requireContext(),
                        getString(R.string.chat_cache_retention_updated_feedback, label)
                );
            });
        });

        view.findViewById(R.id.rowClearChatCache).setOnClickListener(v -> confirmClearChatCache());

        view.findViewById(R.id.rowExportAllCsv).setOnClickListener(v -> {
            MainActivity h = host();
            if (h == null || isDeletingAccount) return;
            if (h.getAllTasks().isEmpty()) {
                TaskDialogHelper.showStyledFeedback(requireContext(), getString(R.string.csv_export_empty));
                return;
            }
            AppLockSessionTracker.suppressNextBackgroundLock();
            exportCsvLauncher.launch(CsvTransferHelper.createExportIntent(null));
        });

        view.findViewById(R.id.rowImportCsv).setOnClickListener(v -> {
            if (!isAdded() || isDeletingAccount) return;
            AppLockSessionTracker.suppressNextBackgroundLock();
            importCsvLauncher.launch(CsvTransferHelper.createImportIntent());
        });

        view.findViewById(R.id.btnEditDisplayName).setOnClickListener(v -> showEditDisplayNameSheet());

        View btnLogout = view.findViewById(R.id.btnLogout);
        btnLogout.setOnClickListener(v -> {
            MainActivity h = host();
            if (h == null || isDeletingAccount) return;
            btnLogout.setEnabled(false);
            StudyLockPreferences.clear(requireContext());
            AppLockSessionTracker.resetSession();
            ReminderPreferences.clearTaskSchedule(requireContext());
            ReminderScheduler.cancel(requireContext());
            DueCardsWidgetProvider.clearAndRefresh(requireContext());
            h.getRepo().signOut();
            GoogleSignInHelper.clearCredentialState(h, () -> {
                if (!h.isFinishing() && !h.isDestroyed()) {
                    h.goToLogin();
                }
            });
        });

        btnDeleteAccount.setOnClickListener(v -> confirmDeleteAccount());

        onDataUpdated();
    }

    @Override
    public void onResume() {
        super.onResume();
        updateChatCacheSection();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (deleteCancellationSignal != null && !deleteCancellationSignal.isCanceled()) {
            deleteCancellationSignal.cancel();
        }
        deleteCancellationSignal = null;
        dismissDeleteProgressDialog();
    }

    @Nullable
    private MainActivity host() {
        return getActivity() instanceof MainActivity ? (MainActivity) getActivity() : null;
    }

    private void commitCsvImport(@NonNull CsvCardCodec.ParseResult parseResult) {
        if (!isAdded()) return;
        MainActivity h = host();
        if (h == null) return;
        h.getRepo().importCsvCardsBatch(
                parseResult.validCards,
                h.getSubjects(),
                null,
                new FirestoreRepository.Callback<FirestoreRepository.CsvImportSummary>() {
                    @Override
                    public void onSuccess(FirestoreRepository.CsvImportSummary summary) {
                        if (!isAdded() || summary == null) return;
                        String msg = summary.createdSubjects > 0
                                ? getString(
                                        R.string.csv_imported_with_subjects_feedback,
                                        summary.importedCards,
                                        summary.createdSubjects)
                                : getString(R.string.csv_imported_feedback, summary.importedCards);
                        TaskDialogHelper.showStyledFeedback(requireContext(), msg);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (!isAdded()) return;
                        TaskDialogHelper.showStyledFeedback(
                                requireContext(),
                                getString(R.string.csv_import_failed, errorMessage)
                        );
                    }
                }
        );
    }

    @Override
    public void onDataUpdated() {
        if (!isAdded() || getView() == null) return;
        MainActivity host = host();
        if (host == null) return;

        String name = host.getDisplayName();
        String email = host.getRepo().getCurrentUser() != null ? host.getRepo().getCurrentUser().getEmail() : "";
        txtAvatar.setText(computeInitials(name, email));
        txtDisplayName.setText(name != null && !name.trim().isEmpty()
                ? name.trim() : getString(R.string.common_learner));
        updateStudyLockBadge();
        updateChatCacheSection();
        updateLanguageBadge();
    }

    private void updateStudyLockBadge() {
        if (!isAdded() || txtStudyLockValue == null) return;
        MainActivity host = host();
        String uid = host != null ? host.getRepo().getCurrentUid() : null;
        boolean enabled = StudyLockPreferences.isEnabled(requireContext(), uid);
        txtStudyLockValue.setText(enabled ? R.string.settings_study_lock_on : R.string.settings_study_lock_off);
    }

    private void updateChatCacheSection() {
        if (!isAdded() || txtChatCacheSummary == null || txtChatCacheRetentionValue == null) return;
        MainActivity host = host();
        String uid = host != null ? host.getRepo().getCurrentUid() : null;
        int retentionDays = ChatCachePreferences.getRetentionDays(requireContext(), uid);
        ChatCacheStore.CacheStats stats = ChatCacheStore.getStats(requireContext(), uid, retentionDays);

        String formattedSize = ChatRetentionPolicy.formatByteSize(stats.getSizeBytes());
        if (stats.getMessageCount() == 1) {
            txtChatCacheSummary.setText(
                    getString(R.string.settings_chat_cache_subtitle_single, formattedSize));
        } else {
            txtChatCacheSummary.setText(
                    getString(R.string.settings_chat_cache_subtitle_format, stats.getMessageCount(), formattedSize));
        }
        txtChatCacheRetentionValue.setText(
                ChatCacheSheetHelper.formatShortLabel(requireContext(), retentionDays));

        boolean hasCache = stats.getMessageCount() > 0 || stats.getSizeBytes() > 0;
        if (txtClearChatCacheTitle != null) {
            txtClearChatCacheTitle.setTextColor(ThemeColors.resolve(
                    requireContext(),
                    hasCache ? R.attr.arTextPrimary : R.attr.arTextSecondary
            ));
        }
        if (txtClearChatCacheAction != null) {
            txtClearChatCacheAction.setText(hasCache
                    ? R.string.settings_chat_cache_clear_action
                    : R.string.settings_chat_cache_clear_empty);
            txtClearChatCacheAction.setTextColor(ThemeColors.resolve(
                    requireContext(),
                    hasCache ? R.attr.arError : R.attr.arTextSecondary
            ));
        }
    }

    private void confirmClearChatCache() {
        MainActivity host = host();
        if (host == null || isDeletingAccount) return;
        String uid = host.getRepo().getCurrentUid();
        int retentionDays = ChatCachePreferences.getRetentionDays(requireContext(), uid);
        ChatCacheStore.CacheStats stats = ChatCacheStore.getStats(requireContext(), uid, retentionDays);
        if (stats.getMessageCount() == 0 && stats.getSizeBytes() == 0) {
            TaskDialogHelper.showStyledFeedback(
                    requireContext(),
                    getString(R.string.chat_cache_already_empty_feedback));
            return;
        }

        String formattedSize = ChatRetentionPolicy.formatByteSize(stats.getSizeBytes());
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.chat_cache_clear_dialog_title)
                .setMessage(getString(
                        R.string.chat_cache_clear_dialog_message,
                        stats.getMessageCount(),
                        formattedSize))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.chat_cache_clear_confirm, (dialog, which) -> {
                    ChatCacheStore.clear(requireContext(), uid);
                    updateChatCacheSection();
                    TaskDialogHelper.showStyledFeedback(
                            requireContext(),
                            getString(R.string.chat_cache_cleared_feedback));
                })
                .show();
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
                TaskDialogHelper.showStyledFeedback(
                        requireContext(),
                        getString(R.string.settings_reminder_off_feedback));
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
                            TaskDialogHelper.showStyledFeedback(
                                    requireContext(),
                                    getString(R.string.settings_reminder_set_feedback, formatted));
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
        txtReminderTime.setTextColor(ThemeColors.resolve(
                requireContext(),
                enabled ? R.attr.arStreakFg : R.attr.arTextMuted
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
        TaskDialogHelper.showStyledFeedback(
                requireContext(),
                getString(R.string.settings_reminder_set_feedback, formatted));
    }

    @NonNull
    private String resolveCurrentLanguageTag() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (locales.isEmpty() || locales.get(0) == null) {
            return "";
        }
        String lang = locales.get(0).getLanguage();
        if ("id".equalsIgnoreCase(lang) || "in".equalsIgnoreCase(lang)) {
            return "id";
        }
        return "en";
    }

    private void updateLanguageBadge() {
        if (!isAdded() || txtLanguageValue == null) return;
        String current = resolveCurrentLanguageTag();
        if ("id".equals(current)) {
            txtLanguageValue.setText(R.string.settings_language_indonesian);
        } else if ("en".equals(current)) {
            txtLanguageValue.setText(R.string.settings_language_english);
        } else {
            txtLanguageValue.setText(R.string.settings_language_system);
        }
    }

    private void showLanguageSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        View sheetView = LayoutInflater.from(requireContext()).inflate(R.layout.bottom_sheet_language, null);

        View optSystem = sheetView.findViewById(R.id.optLangSystem);
        View optEnglish = sheetView.findViewById(R.id.optLangEnglish);
        View optIndonesian = sheetView.findViewById(R.id.optLangIndonesian);
        optSystem.setClipToOutline(true);
        optEnglish.setClipToOutline(true);
        optIndonesian.setClipToOutline(true);

        String currentTag = resolveCurrentLanguageTag();
        sheetView.findViewById(R.id.chkLangSystem).setVisibility(
                "".equals(currentTag) ? View.VISIBLE : View.INVISIBLE);
        sheetView.findViewById(R.id.chkLangEnglish).setVisibility(
                "en".equals(currentTag) ? View.VISIBLE : View.INVISIBLE);
        sheetView.findViewById(R.id.chkLangIndonesian).setVisibility(
                "id".equals(currentTag) ? View.VISIBLE : View.INVISIBLE);

        View.OnClickListener pick = v -> {
            String chosen = "";
            if (v.getId() == R.id.optLangEnglish) {
                chosen = "en";
            } else if (v.getId() == R.id.optLangIndonesian) {
                chosen = "id";
            }
            sheet.dismiss();
            if (!chosen.equals(currentTag)) {
                LocaleListCompat targetLocales = chosen.isEmpty()
                        ? LocaleListCompat.getEmptyLocaleList()
                        : LocaleListCompat.forLanguageTags(chosen);
                AppCompatDelegate.setApplicationLocales(targetLocales);
                updateLanguageBadge();
            }
        };

        optSystem.setOnClickListener(pick);
        optEnglish.setOnClickListener(pick);
        optIndonesian.setOnClickListener(pick);

        sheet.setContentView(sheetView);
        TaskDialogHelper.expandBottomSheet(sheet);
        sheet.show();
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
                txtAppearanceValue.setText(ThemePreferences.getShortLabel(requireContext(), chosen));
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
                til.setError(getString(R.string.settings_display_name_required));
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
                    TaskDialogHelper.showStyledFeedback(
                            requireContext(),
                            getString(R.string.settings_display_name_updated));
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

    private void confirmDeleteAccount() {
        MainActivity host = host();
        if (host == null || isDeletingAccount) return;

        // 3g. Offline pre-check before starting
        if (!GoogleSignInHelper.isOnline(requireContext())) {
            showInfoDialog(
                    getString(R.string.delete_account_offline_title),
                    getString(R.string.delete_account_offline_message));
            return;
        }

        // 3a. Confirm dialog (no password prompt)
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.delete_account_dialog_title)
                .setMessage(R.string.delete_account_dialog_message)
                .setNegativeButton(R.string.delete_account_cancel, null)
                .setPositiveButton(R.string.delete_account_continue, (dialog, which) ->
                        beginGoogleReauthAndDelete())
                .show();
    }

    private void beginGoogleReauthAndDelete() {
        MainActivity host = host();
        if (host == null || !isAdded() || isDeletingAccount) return;

        if (!GoogleSignInHelper.isOnline(requireContext())) {
            showInfoDialog(
                    getString(R.string.delete_account_offline_title),
                    getString(R.string.delete_account_offline_message));
            return;
        }

        setDeletingState(true);
        AppLockSessionTracker.suppressNextBackgroundLock();
        deleteCancellationSignal = new CancellationSignal();
        String serverClientId = getString(R.string.default_web_client_id);

        // 3b & 3c. Reauthenticate with a fresh Google credential; abort on cancel or mismatch
        GoogleSignInHelper.reauthenticateCurrentUser(
                host,
                serverClientId,
                deleteCancellationSignal,
                new GoogleSignInHelper.ReauthCallback() {
                    @Override
                    public void onReauthenticated(@NonNull FirebaseUser user) {
                        if (!isAdded() || host.isFinishing() || host.isDestroyed()) return;
                        deleteFirestoreThenAuthUser(host, user);
                    }

                    @Override
                    public void onWrongAccount(@NonNull String message) {
                        if (!isAdded()) return;
                        setDeletingState(false);
                        showInfoDialog(
                                getString(R.string.delete_account_mismatch_title),
                                message);
                    }

                    @Override
                    public void onCancelled() {
                        if (!isAdded()) return;
                        setDeletingState(false);
                        TaskDialogHelper.showStyledFeedback(
                                requireContext(),
                                getString(R.string.delete_account_cancelled));
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (!isAdded()) return;
                        setDeletingState(false);
                        if (!GoogleSignInHelper.isOnline(requireContext())) {
                            showInfoDialog(
                                    getString(R.string.delete_account_offline_title),
                                    getString(R.string.delete_account_offline_message));
                        } else {
                            showInfoDialog(
                                    getString(R.string.delete_account_error_title),
                                    message);
                        }
                    }
                }
        );
    }

    private void deleteFirestoreThenAuthUser(
            @NonNull MainActivity host,
            @NonNull FirebaseUser user
    ) {
        if (!GoogleSignInHelper.isOnline(host)) {
            setDeletingState(false);
            showInfoDialog(
                    getString(R.string.delete_account_offline_title),
                    getString(R.string.delete_account_offline_message));
            return;
        }

        showDeleteProgressDialog();
        final String uid = user.getUid();

        // 3d. Delete Firestore data first (review_log, tasks, subjects, then users/{uid})
        host.getRepo().deleteUserDataForUid(uid, new FirestoreRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void data) {
                if (host.isFinishing() || host.isDestroyed()) return;
                // 3e. Only if all Firestore deletion succeeded: delete Firebase Auth user
                user.delete()
                        .addOnSuccessListener(unused -> {
                            Log.i(TAG_ACCOUNT_DELETION, "Firebase Auth user deleted for uid=" + uid);
                            StudyLockPreferences.clear(host);
                            AppLockSessionTracker.resetSession();
                            ReminderPreferences.clearTaskSchedule(host);
                            ReminderScheduler.cancel(host);
                            OnboardingPreferences.clearForUid(host, uid);
                            ChatCacheStore.clear(host, uid);
                            ChatCachePreferences.clearForUid(host, uid);
                            CardImageStore.clearAllForUser(host, uid);
                            DueCardsWidgetProvider.clearAndRefresh(host);
                            // 3f. ClearCredentialStateRequest, then return to LoginActivity
                            GoogleSignInHelper.clearCredentialState(host, () -> {
                                dismissDeleteProgressDialog();
                                if (!host.isFinishing() && !host.isDestroyed()) {
                                    host.goToLogin();
                                }
                            });
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG_ACCOUNT_DELETION, "Firebase Auth user.delete() failed", e);
                            dismissDeleteProgressDialog();
                            if (!isAdded()) return;
                            setDeletingState(false);
                            showInfoDialog(
                                    getString(R.string.delete_account_error_title),
                                    GoogleSignInHelper.mapFirebaseAuthException(e));
                        });
            }

            @Override
            public void onError(String errorMessage) {
                // Data deletion failed: do NOT delete the Auth user
                Log.e(TAG_ACCOUNT_DELETION,
                        "Firestore data deletion failed; Auth user NOT deleted: " + errorMessage);
                dismissDeleteProgressDialog();
                if (!isAdded()) return;
                setDeletingState(false);
                showInfoDialog(
                        getString(R.string.delete_account_error_title),
                        getString(R.string.delete_account_data_failed_prefix) + " " + errorMessage);
            }
        });
    }

    private void setDeletingState(boolean deleting) {
        isDeletingAccount = deleting;
        if (btnDeleteAccount != null) {
            btnDeleteAccount.setEnabled(!deleting);
            btnDeleteAccount.setAlpha(deleting ? 0.55f : 1.0f);
        }
    }

    private void showDeleteProgressDialog() {
        if (!isAdded()) return;
        dismissDeleteProgressDialog();

        float d = getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int padH = (int) (24 * d);
        int padV = (int) (20 * d);
        row.setPadding(padH, padV, padH, padV);

        ProgressBar spinner = new ProgressBar(requireContext());
        int size = (int) (24 * d);
        row.addView(spinner, new LinearLayout.LayoutParams(size, size));

        TextView msg = new TextView(requireContext());
        msg.setText(R.string.delete_account_progress_message);
        msg.setTextAppearance(R.style.TextAppearance_AR_Body);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart((int) (16 * d));
        row.addView(msg, lp);

        deleteProgressDialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.delete_account_progress_title)
                .setView(row)
                .setCancelable(false)
                .show();
    }

    private void dismissDeleteProgressDialog() {
        if (deleteProgressDialog != null && deleteProgressDialog.isShowing()) {
            try {
                deleteProgressDialog.dismiss();
            } catch (Exception ignored) {
                // Dialog window already detached
            }
        }
        deleteProgressDialog = null;
    }

    private void showInfoDialog(@NonNull String title, @NonNull String message) {
        if (!isAdded()) return;
        new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
