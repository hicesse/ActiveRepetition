package com.hicesse.activerepetition.update;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.view.KeyEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.hicesse.activerepetition.BuildConfig;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ArchivistConfigPreferences;
import com.hicesse.activerepetition.ui.TaskDialogHelper;

/**
 * Checks Firestore {@code app_config/android} for minimum and latest supported versions
 * and presents either a blocking force-update dialog or a dismissible update prompt.
 */
public final class AppUpdateChecker {

    private static final String TAG = "AppUpdateChecker";
    public static final String COLLECTION_APP_CONFIG = "app_config";
    public static final String DOC_ANDROID = "android";

    public static final String FIELD_MIN_VERSION_CODE = "min_version_code";
    public static final String FIELD_LATEST_VERSION_CODE = "latest_version_code";
    public static final String FIELD_LATEST_VERSION_NAME = "latest_version_name";
    public static final String FIELD_UPDATE_URL = "update_url";
    public static final String FIELD_UPDATE_MESSAGE = "update_message";
    public static final String FIELD_AI_ENABLED = "ai_enabled";
    public static final String FIELD_AI_PROXY_URL = "ai_proxy_url";

    @Nullable
    private AlertDialog activeDialog;
    @Nullable
    private UpdatePolicy.Status activeStatus;
    private long activeTargetVersionCode = 0L;

    /**
     * Immediately enforces any locally cached force-update rule, then fetches fresh
     * server configuration from Firestore {@code app_config/android}.
     */
    public void checkForUpdates(@NonNull Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        // 1. Offline-resistant enforcement: if this device already learned it is below
        //    min_version_code, enforce immediately before waiting for the network.
        UpdatePolicy.Config cached = UpdatePreferences.loadCachedConfig(activity);
        if (cached != null
                && UpdatePolicy.evaluate(BuildConfig.VERSION_CODE, cached) == UpdatePolicy.Status.FORCE_UPDATE) {
            showForceUpdateDialog(activity, cached);
        }

        // 2. Fetch authoritative server config.
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_APP_CONFIG)
                .document(DOC_ANDROID)
                .get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    handleServerSnapshot(activity, snapshot);
                })
                .addOnFailureListener(e -> {
                    // Offline or config rules not yet published: keep any cached force-update active,
                    // otherwise fail open so normal offline study continues uninterrupted.
                    Log.w(TAG, "Remote version check skipped: " + e.getMessage());
                });
    }

    private void handleServerSnapshot(@NonNull Activity activity, @NonNull DocumentSnapshot snapshot) {
        if (!snapshot.exists()) {
            UpdatePreferences.clearConfig(activity);
            dismiss();
            return;
        }

        long minCode = UpdatePolicy.parseVersionCode(snapshot.get(FIELD_MIN_VERSION_CODE));
        long latestCode = UpdatePolicy.parseVersionCode(snapshot.get(FIELD_LATEST_VERSION_CODE));
        String latestName = snapshot.getString(FIELD_LATEST_VERSION_NAME);
        String updateUrl = snapshot.getString(FIELD_UPDATE_URL);
        String updateMessage = snapshot.getString(FIELD_UPDATE_MESSAGE);

        Boolean aiEnabledField = snapshot.getBoolean(FIELD_AI_ENABLED);
        boolean aiEnabled = aiEnabledField == null || aiEnabledField;
        String aiProxyUrl = snapshot.getString(FIELD_AI_PROXY_URL);
        ArchivistConfigPreferences.saveRemoteConfig(activity, aiEnabled, aiProxyUrl);

        UpdatePolicy.Config config = new UpdatePolicy.Config(
                minCode,
                latestCode,
                latestName,
                updateUrl,
                updateMessage
        );
        UpdatePreferences.saveConfig(activity, config);

        UpdatePolicy.Status status = UpdatePolicy.evaluate(BuildConfig.VERSION_CODE, config);
        if (status == UpdatePolicy.Status.FORCE_UPDATE) {
            showForceUpdateDialog(activity, config);
        } else if (status == UpdatePolicy.Status.OPTIONAL_UPDATE) {
            if (activeStatus == UpdatePolicy.Status.FORCE_UPDATE) {
                dismiss();
            }
            if (!UpdatePreferences.isOptionalDismissed(config.latestVersionCode)) {
                showOptionalUpdateDialog(activity, config);
            }
        } else {
            dismiss();
        }
    }

    private void showForceUpdateDialog(@NonNull Activity activity, @NonNull UpdatePolicy.Config config) {
        long targetCode = Math.max(config.minVersionCode, config.latestVersionCode);
        if (activeDialog != null
                && activeDialog.isShowing()
                && activeStatus == UpdatePolicy.Status.FORCE_UPDATE
                && activeTargetVersionCode == targetCode) {
            return;
        }
        dismiss();

        String versionLabel = UpdatePolicy.formatVersionLabel(config.latestVersionName);
        String baseMessage = versionLabel.isEmpty()
                ? activity.getString(R.string.update_required_message_generic)
                : activity.getString(R.string.update_required_message, versionLabel);
        String fullMessage = appendOptionalNote(baseMessage, config.updateMessage);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.update_required_title)
                .setMessage(fullMessage)
                .setCancelable(false)
                .setPositiveButton(R.string.update_action_now, null)
                .setNegativeButton(R.string.update_action_close, (d, which) -> activity.finishAffinity())
                .create();

        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                activity.finishAffinity();
                return true;
            }
            return keyCode == KeyEvent.KEYCODE_BACK;
        });

        dialog.show();

        // Keep dialog locked open when launching the browser so pressing Back cannot bypass it.
        if (dialog.getButton(DialogInterface.BUTTON_POSITIVE) != null) {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(
                    v -> openUpdateUrl(activity, config.updateUrl));
        }

        activeDialog = dialog;
        activeStatus = UpdatePolicy.Status.FORCE_UPDATE;
        activeTargetVersionCode = targetCode;
    }

    private void showOptionalUpdateDialog(@NonNull Activity activity, @NonNull UpdatePolicy.Config config) {
        if (activeDialog != null
                && activeDialog.isShowing()
                && activeStatus == UpdatePolicy.Status.OPTIONAL_UPDATE
                && activeTargetVersionCode == config.latestVersionCode) {
            return;
        }
        dismiss();

        String versionLabel = UpdatePolicy.formatVersionLabel(config.latestVersionName);
        String baseMessage = versionLabel.isEmpty()
                ? activity.getString(R.string.update_available_message_generic, BuildConfig.VERSION_NAME)
                : activity.getString(R.string.update_available_message, versionLabel, BuildConfig.VERSION_NAME);
        String fullMessage = appendOptionalNote(baseMessage, config.updateMessage);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.update_available_title)
                .setMessage(fullMessage)
                .setCancelable(true)
                .setPositiveButton(R.string.update_action_now, (d, which) -> {
                    UpdatePreferences.markOptionalDismissed(config.latestVersionCode);
                    openUpdateUrl(activity, config.updateUrl);
                })
                .setNegativeButton(R.string.update_action_later, (d, which) ->
                        UpdatePreferences.markOptionalDismissed(config.latestVersionCode))
                .setOnCancelListener(d -> UpdatePreferences.markOptionalDismissed(config.latestVersionCode))
                .create();

        dialog.show();

        activeDialog = dialog;
        activeStatus = UpdatePolicy.Status.OPTIONAL_UPDATE;
        activeTargetVersionCode = config.latestVersionCode;
    }

    @NonNull
    private static String appendOptionalNote(@NonNull String baseMessage, @NonNull String note) {
        if (note.isEmpty()) {
            return baseMessage;
        }
        return baseMessage + "\n\n" + note;
    }

    private static void openUpdateUrl(@NonNull Activity activity, @NonNull String rawUrl) {
        String safeUrl = UpdatePolicy.sanitizeUpdateUrl(rawUrl);
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            TaskDialogHelper.showStyledFeedback(
                    activity,
                    activity.getString(R.string.update_open_browser_error));
        }
    }

    public void dismiss() {
        if (activeDialog != null && activeDialog.isShowing()) {
            try {
                activeDialog.dismiss();
            } catch (Exception ignored) {
                // Window already detached
            }
        }
        activeDialog = null;
        activeStatus = null;
        activeTargetVersionCode = 0L;
    }
}
