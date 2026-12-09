package com.hicesse.activerepetition.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.CsvCardCodec;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Storage Access Framework (SAF) implicit-Intent helper for RFC-4180 CSV export and preview-gated import (F5).
 * Requires zero storage permissions.
 */
public final class CsvTransferHelper {

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ar-csv-io");
        t.setDaemon(true);
        return t;
    });
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private CsvTransferHelper() {
    }

    @NonNull
    public static Intent createExportIntent(@Nullable String subjectTitle) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(
                Intent.EXTRA_TITLE,
                CsvCardCodec.buildExportFilename(subjectTitle, DateUtils.todayStr())
        );
        return intent;
    }

    @NonNull
    public static Intent createImportIntent() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/csv",
                "text/comma-separated-values",
                "application/csv",
                "text/plain"
        });
        return intent;
    }

    public static void exportToUriAsync(
            @NonNull Context context,
            @NonNull Uri uri,
            @NonNull List<StudyTask> tasks,
            @NonNull List<Subject> subjects,
            @NonNull FirestoreRepository.Callback<Integer> callback
    ) {
        Context appCtx = context.getApplicationContext();
        List<StudyTask> taskSnapshot = new ArrayList<>(tasks);
        Map<String, String> subjectMap = new HashMap<>();
        for (Subject s : subjects) {
            if (s != null && s.getId() != null) {
                subjectMap.put(s.getId(), s.getTitle() != null ? s.getTitle() : "");
            }
        }

        IO_EXECUTOR.execute(() -> {
            try {
                String csv = CsvCardCodec.exportToCsv(taskSnapshot, subjectMap);
                byte[] utf8 = csv.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = appCtx.getContentResolver().openOutputStream(uri, "wt")) {
                    if (os == null) {
                        postError(callback, appCtx.getString(R.string.csv_error_open_output));
                        return;
                    }
                    os.write(utf8);
                    os.flush();
                }
                int count = taskSnapshot.size();
                MAIN_HANDLER.post(() -> callback.onSuccess(count));
            } catch (IOException | SecurityException e) {
                String msg = e.getMessage() != null
                        ? e.getMessage()
                        : appCtx.getString(R.string.csv_error_write_failed);
                postError(callback, msg);
            }
        });
    }

    public static void readAndParseImportUriAsync(
            @NonNull Context context,
            @NonNull Uri uri,
            @Nullable String fixedSubjectTitle,
            @NonNull FirestoreRepository.Callback<CsvCardCodec.ParseResult> callback
    ) {
        Context appCtx = context.getApplicationContext();
        String defaultNextReview = DateUtils.tomorrowStr(DateUtils.todayStr());
        IO_EXECUTOR.execute(() -> {
            try (InputStream is = appCtx.getContentResolver().openInputStream(uri)) {
                if (is == null) {
                    postError(callback, appCtx.getString(R.string.csv_error_open_input));
                    return;
                }
                byte[] rawBytes = readBoundedBytes(is, CsvCardCodec.MAX_FILE_BYTES + 1);
                CsvCardCodec.ParseResult result = CsvCardCodec.parseBytes(
                        rawBytes, fixedSubjectTitle, defaultNextReview);
                MAIN_HANDLER.post(() -> callback.onSuccess(result));
            } catch (IOException | SecurityException e) {
                String msg = e.getMessage() != null
                        ? e.getMessage()
                        : appCtx.getString(R.string.csv_error_read_failed);
                postError(callback, msg);
            }
        });
    }

    public static void showImportPreviewDialog(
            @NonNull Context context,
            @NonNull CsvCardCodec.ParseResult parseResult,
            @NonNull List<Subject> existingSubjects,
            @Nullable String fixedSubjectTitle,
            @NonNull Runnable onConfirm
    ) {
        if (context instanceof Activity) {
            Activity act = (Activity) context;
            if (act.isFinishing() || act.isDestroyed()) {
                return;
            }
        }
        if (parseResult.hasFatalError()) {
            new AlertDialog.Builder(context)
                    .setTitle(R.string.csv_preview_title)
                    .setMessage(parseResult.fatalError)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }

        if (parseResult.validCards.isEmpty()) {
            new AlertDialog.Builder(context)
                    .setTitle(R.string.csv_preview_title)
                    .setMessage(buildSkippedSummaryOnly(context, parseResult))
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }

        StringBuilder msg = new StringBuilder();
        String targetDesc;
        if (fixedSubjectTitle != null && !fixedSubjectTitle.trim().isEmpty()) {
            targetDesc = fixedSubjectTitle.trim();
        } else {
            int totalSubj = parseResult.distinctSubjects.size();
            int newSubjCount = countNewSubjects(parseResult.distinctSubjects, existingSubjects);
            targetDesc = newSubjCount > 0
                    ? context.getString(R.string.csv_preview_subjects_with_new, totalSubj, newSubjCount)
                    : context.getString(R.string.csv_preview_subjects_existing, totalSubj);
        }

        int validCount = parseResult.validCards.size();
        msg.append(validCount == 1
                ? context.getString(R.string.csv_preview_one_valid_summary, targetDesc)
                : context.getString(R.string.csv_preview_valid_summary, validCount, targetDesc));

        msg.append("\n\n").append(context.getString(R.string.csv_preview_sample_header));
        int sampleLimit = Math.min(4, validCount);
        for (int i = 0; i < sampleLimit; i++) {
            CsvCardCodec.ParsedCard c = parseResult.validCards.get(i);
            String titlePreview = c.title.length() > 60 ? c.title.substring(0, 57) + "…" : c.title;
            msg.append("\n• ").append(titlePreview);
        }
        if (validCount > sampleLimit) {
            msg.append("\n").append(context.getString(
                    R.string.csv_preview_more_items, validCount - sampleLimit));
        }

        if (!parseResult.rowErrors.isEmpty()) {
            msg.append("\n\n").append(context.getString(
                    R.string.csv_preview_skipped_header, parseResult.rowErrors.size()));
            int errLimit = Math.min(5, parseResult.rowErrors.size());
            for (int i = 0; i < errLimit; i++) {
                CsvCardCodec.RowError err = parseResult.rowErrors.get(i);
                msg.append("\n• ").append(context.getString(
                        R.string.csv_preview_row_error_format, err.lineNumber, err.reason));
            }
            if (parseResult.rowErrors.size() > errLimit) {
                msg.append("\n").append(context.getString(
                        R.string.csv_preview_more_items, parseResult.rowErrors.size() - errLimit));
            }
        }

        if (!parseResult.warnings.isEmpty()) {
            msg.append("\n\n").append(context.getString(
                    R.string.csv_preview_warnings_header, parseResult.warnings.size()));
            int warnLimit = Math.min(3, parseResult.warnings.size());
            for (int i = 0; i < warnLimit; i++) {
                msg.append("\n• ").append(parseResult.warnings.get(i));
            }
            if (parseResult.warnings.size() > warnLimit) {
                msg.append("\n").append(context.getString(
                        R.string.csv_preview_more_items, parseResult.warnings.size() - warnLimit));
            }
        }

        String confirmLabel = validCount == 1
                ? context.getString(R.string.csv_preview_confirm_one)
                : context.getString(R.string.csv_preview_confirm_format, validCount);

        new AlertDialog.Builder(context)
                .setTitle(R.string.csv_preview_title)
                .setMessage(msg.toString())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(confirmLabel, (d, which) -> onConfirm.run())
                .show();
    }

    @NonNull
    private static String buildSkippedSummaryOnly(
            @NonNull Context context,
            @NonNull CsvCardCodec.ParseResult parseResult
    ) {
        StringBuilder sb = new StringBuilder(context.getString(R.string.csv_preview_no_valid_cards));
        if (!parseResult.rowErrors.isEmpty()) {
            sb.append("\n\n").append(context.getString(
                    R.string.csv_preview_skipped_header, parseResult.rowErrors.size()));
            int limit = Math.min(6, parseResult.rowErrors.size());
            for (int i = 0; i < limit; i++) {
                CsvCardCodec.RowError err = parseResult.rowErrors.get(i);
                sb.append("\n• ").append(context.getString(
                        R.string.csv_preview_row_error_format, err.lineNumber, err.reason));
            }
        }
        return sb.toString();
    }

    private static int countNewSubjects(
            @NonNull Set<String> parsedSubjects,
            @NonNull List<Subject> existingSubjects
    ) {
        Set<String> existingLower = new HashSet<>();
        for (Subject s : existingSubjects) {
            if (s != null && s.getTitle() != null) {
                existingLower.add(s.getTitle().trim().toLowerCase(Locale.US));
            }
        }
        int created = 0;
        for (String name : parsedSubjects) {
            if (!existingLower.contains(name.trim().toLowerCase(Locale.US))) {
                created++;
            }
        }
        return created;
    }

    @NonNull
    private static byte[] readBoundedBytes(@NonNull InputStream is, int maxBytesToRead) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] buf = new byte[4096];
        int total = 0;
        int n;
        while ((n = is.read(buf)) != -1) {
            int take = Math.min(n, maxBytesToRead - total);
            if (take > 0) {
                out.write(buf, 0, take);
                total += take;
            }
            if (total >= maxBytesToRead) {
                break;
            }
        }
        return out.toByteArray();
    }

    private static <T> void postError(
            @NonNull FirestoreRepository.Callback<T> cb,
            @NonNull String message
    ) {
        MAIN_HANDLER.post(() -> cb.onError(message));
    }
}
