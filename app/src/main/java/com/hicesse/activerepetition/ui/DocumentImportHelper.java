package com.hicesse.activerepetition.ui;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.domain.DocumentTextExtractor;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Storage Access Framework (SAF) helper for importing text securely from .pdf, .pptx, .docx,
 * .md, and .txt files without storage permissions.
 */
public final class DocumentImportHelper {

    public interface Callback {
        void onSuccess(
                @NonNull String fileName,
                @NonNull DocumentTextExtractor.ExtractionResult result
        );

        void onError(@NonNull String localizedMessage);
    }

    public interface DetailedCallback {
        void onSuccess(
                @NonNull String fileName,
                @NonNull DocumentTextExtractor.ExtractionResult result
        );

        void onError(
                @NonNull String fileName,
                @NonNull DocumentTextExtractor.FileKind fileKind,
                @NonNull DocumentTextExtractor.ErrorCode errorCode,
                @NonNull String localizedMessage
        );
    }

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ar-doc-import-io");
        t.setDaemon(true);
        return t;
    });
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private DocumentImportHelper() {}

    @NonNull
    public static Intent createOpenDocumentIntent() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/plain",
                "text/markdown",
                "text/x-markdown",
                "text/csv",
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "application/octet-stream"
        });
        return intent;
    }

    public static void extractDocumentAsync(
            @NonNull Context context,
            @NonNull Uri uri,
            int maxChars,
            @NonNull Callback callback
    ) {
        extractDocumentDetailedAsync(context, uri, maxChars, new DetailedCallback() {
            @Override
            public void onSuccess(
                    @NonNull String fileName,
                    @NonNull DocumentTextExtractor.ExtractionResult result
            ) {
                callback.onSuccess(fileName, result);
            }

            @Override
            public void onError(
                    @NonNull String fileName,
                    @NonNull DocumentTextExtractor.FileKind fileKind,
                    @NonNull DocumentTextExtractor.ErrorCode errorCode,
                    @NonNull String localizedMessage
            ) {
                callback.onError(localizedMessage);
            }
        });
    }

    public static void extractDocumentDetailedAsync(
            @NonNull Context context,
            @NonNull Uri uri,
            int maxChars,
            @NonNull DetailedCallback callback
    ) {
        Context appCtx = context.getApplicationContext();
        IO_EXECUTOR.execute(() -> {
            ContentResolver cr = appCtx.getContentResolver();
            String fileName = queryDisplayName(cr, uri);
            String safeName = fileName != null && !fileName.trim().isEmpty()
                    ? fileName.trim()
                    : "document";
            long declaredSize = queryDeclaredSize(cr, uri);
            if (declaredSize > DocumentTextExtractor.MAX_RAW_FILE_BYTES) {
                postDetailedError(
                        callback,
                        safeName,
                        DocumentTextExtractor.FileKind.UNSUPPORTED,
                        DocumentTextExtractor.ErrorCode.FILE_TOO_LARGE,
                        appCtx.getString(R.string.doc_err_too_large));
                return;
            }
            String mimeType = cr.getType(uri);

            try (InputStream is = cr.openInputStream(uri)) {
                if (is == null) {
                    postDetailedError(
                            callback,
                            safeName,
                            DocumentTextExtractor.FileKind.UNSUPPORTED,
                            DocumentTextExtractor.ErrorCode.PARSE_FAILED,
                            appCtx.getString(R.string.csv_error_open_input));
                    return;
                }
                DocumentTextExtractor.ExtractionResult res =
                        DocumentTextExtractor.extract(is, fileName, mimeType, maxChars);
                if (res.isSuccess()) {
                    MAIN_HANDLER.post(() -> callback.onSuccess(safeName, res));
                } else {
                    postDetailedError(
                            callback,
                            safeName,
                            res.getFileKind(),
                            res.getErrorCode(),
                            mapErrorMessage(appCtx, res.getErrorCode()));
                }
            } catch (Exception e) {
                postDetailedError(
                        callback,
                        safeName,
                        DocumentTextExtractor.FileKind.UNSUPPORTED,
                        DocumentTextExtractor.ErrorCode.PARSE_FAILED,
                        appCtx.getString(R.string.doc_err_parse_failed));
            }
        });
    }

    @Nullable
    private static String queryDisplayName(@NonNull ContentResolver cr, @NonNull Uri uri) {
        try (Cursor cursor = cr.query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    return cursor.getString(idx);
                }
            }
        } catch (Exception ignored) {
            // Fall back to URI last segment
        }
        return uri.getLastPathSegment();
    }

    private static long queryDeclaredSize(@NonNull ContentResolver cr, @NonNull Uri uri) {
        try (Cursor cursor = cr.query(
                uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cursor.isNull(idx)) {
                    return cursor.getLong(idx);
                }
            }
        } catch (Exception ignored) {
            // Proceed to bounded stream read
        }
        return -1L;
    }

    @NonNull
    private static String mapErrorMessage(
            @NonNull Context ctx,
            @NonNull DocumentTextExtractor.ErrorCode errorCode
    ) {
        switch (errorCode) {
            case UNSUPPORTED_TYPE:
                return ctx.getString(R.string.doc_err_unsupported);
            case FILE_TOO_LARGE:
                return ctx.getString(R.string.doc_err_too_large);
            case INVALID_FILE_SIGNATURE:
                return ctx.getString(R.string.doc_err_invalid_signature);
            case UNSAFE_ARCHIVE:
                return ctx.getString(R.string.doc_err_unsafe_archive);
            case ENCRYPTED_PDF:
                return ctx.getString(R.string.doc_err_encrypted_pdf);
            case NO_EXTRACTABLE_TEXT:
                return ctx.getString(R.string.doc_err_no_text);
            case PARSE_FAILED:
            default:
                return ctx.getString(R.string.doc_err_parse_failed);
        }
    }

    private static void postDetailedError(
            @NonNull DetailedCallback callback,
            @NonNull String fileName,
            @NonNull DocumentTextExtractor.FileKind fileKind,
            @NonNull DocumentTextExtractor.ErrorCode errorCode,
            @NonNull String message
    ) {
        MAIN_HANDLER.post(() -> callback.onError(fileName, fileKind, errorCode, message));
    }
}
