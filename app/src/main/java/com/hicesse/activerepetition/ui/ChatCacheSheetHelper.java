package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ChatCachePreferences;
import com.hicesse.activerepetition.ai.ChatCacheStore;
import com.hicesse.activerepetition.ai.ChatRetentionPolicy;

/**
 * Reusable BottomSheet for choosing Card #00 local chat auto-delete retention.
 * Shared between SettingsFragment and ArchivistChatActivity.
 */
public final class ChatCacheSheetHelper {

    public interface OnRetentionSelectedListener {
        void onRetentionSelected(int retentionDays);
    }

    private ChatCacheSheetHelper() {}

    public static void showRetentionSheet(
            @NonNull Context context,
            @Nullable String uid,
            @Nullable OnRetentionSelectedListener listener
    ) {
        BottomSheetDialog sheet = new BottomSheetDialog(context);
        View sheetView = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_chat_cache, null);

        View optNever = sheetView.findViewById(R.id.optRetentionNever);
        View opt7 = sheetView.findViewById(R.id.optRetention7);
        View opt14 = sheetView.findViewById(R.id.optRetention14);
        View opt30 = sheetView.findViewById(R.id.optRetention30);
        View opt90 = sheetView.findViewById(R.id.optRetention90);

        View[] options = new View[] { optNever, opt7, opt14, opt30, opt90 };
        for (View opt : options) {
            if (opt != null) opt.setClipToOutline(true);
        }

        int current = ChatCachePreferences.getRetentionDays(context, uid);
        sheetView.findViewById(R.id.chkRetentionNever).setVisibility(
                current == ChatRetentionPolicy.RETENTION_NEVER ? View.VISIBLE : View.INVISIBLE);
        sheetView.findViewById(R.id.chkRetention7).setVisibility(
                current == ChatRetentionPolicy.RETENTION_7_DAYS ? View.VISIBLE : View.INVISIBLE);
        sheetView.findViewById(R.id.chkRetention14).setVisibility(
                current == ChatRetentionPolicy.RETENTION_14_DAYS ? View.VISIBLE : View.INVISIBLE);
        sheetView.findViewById(R.id.chkRetention30).setVisibility(
                current == ChatRetentionPolicy.RETENTION_30_DAYS ? View.VISIBLE : View.INVISIBLE);
        sheetView.findViewById(R.id.chkRetention90).setVisibility(
                current == ChatRetentionPolicy.RETENTION_90_DAYS ? View.VISIBLE : View.INVISIBLE);

        View.OnClickListener pick = v -> {
            int chosen = ChatRetentionPolicy.RETENTION_NEVER;
            int id = v.getId();
            if (id == R.id.optRetention7) {
                chosen = ChatRetentionPolicy.RETENTION_7_DAYS;
            } else if (id == R.id.optRetention14) {
                chosen = ChatRetentionPolicy.RETENTION_14_DAYS;
            } else if (id == R.id.optRetention30) {
                chosen = ChatRetentionPolicy.RETENTION_30_DAYS;
            } else if (id == R.id.optRetention90) {
                chosen = ChatRetentionPolicy.RETENTION_90_DAYS;
            }

            sheet.dismiss();
            ChatCachePreferences.setRetentionDays(context, uid, chosen);
            // Immediately apply pruning if the user picked a shorter window
            ChatCacheStore.loadAndPrune(context, uid, chosen);
            if (listener != null) {
                listener.onRetentionSelected(chosen);
            }
        };

        optNever.setOnClickListener(pick);
        opt7.setOnClickListener(pick);
        opt14.setOnClickListener(pick);
        opt30.setOnClickListener(pick);
        opt90.setOnClickListener(pick);

        sheet.setContentView(sheetView);
        TaskDialogHelper.expandBottomSheet(sheet);
        sheet.show();
    }

    @NonNull
    public static String formatShortLabel(@NonNull Context context, int retentionDays) {
        switch (ChatRetentionPolicy.normalizeDays(retentionDays)) {
            case ChatRetentionPolicy.RETENTION_7_DAYS:
                return context.getString(R.string.chat_cache_short_7);
            case ChatRetentionPolicy.RETENTION_14_DAYS:
                return context.getString(R.string.chat_cache_short_14);
            case ChatRetentionPolicy.RETENTION_30_DAYS:
                return context.getString(R.string.chat_cache_short_30);
            case ChatRetentionPolicy.RETENTION_90_DAYS:
                return context.getString(R.string.chat_cache_short_90);
            case ChatRetentionPolicy.RETENTION_NEVER:
            default:
                return context.getString(R.string.chat_cache_short_never);
        }
    }
}
