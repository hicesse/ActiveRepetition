package com.hicesse.activerepetition.ui;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.domain.ImageAttachmentPolicy;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Storage Access Framework (SAF) helper for multimodal study photo preparation and
 * scanned-PDF Page-1 rasterization (S2). Flattens onto a white canvas and re-encodes
 * to JPEG so EXIF metadata (location/device tags) is stripped and sizes stay <= 600 KB.
 */
public final class StudyImageHelper {

    public static final class PreparedImage {
        @NonNull private final String displayName;
        @NonNull private final String base64;
        @NonNull private final String mimeType;
        @NonNull private final Bitmap previewBitmap;
        private final int byteLength;

        public PreparedImage(
                @NonNull String displayName,
                @NonNull String base64,
                @NonNull String mimeType,
                @NonNull Bitmap previewBitmap,
                int byteLength
        ) {
            this.displayName = displayName;
            this.base64 = base64;
            this.mimeType = mimeType;
            this.previewBitmap = previewBitmap;
            this.byteLength = byteLength;
        }

        @NonNull public String getDisplayName() { return displayName; }

        @NonNull public String getBase64() { return base64; }

        @NonNull public String getMimeType() { return mimeType; }

        @NonNull public Bitmap getPreviewBitmap() { return previewBitmap; }

        public int getByteLength() { return byteLength; }
    }

    public interface Callback {
        void onSuccess(@NonNull PreparedImage image);
        void onError(@NonNull String localizedMessage);
    }

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ar-image-prep-io");
        t.setDaemon(true);
        return t;
    });
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final int[] JPEG_QUALITIES = new int[] { 80, 68, 55, 42 };

    private StudyImageHelper() {}

    @NonNull
    public static Intent createPickImageIntent() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {
                ImageAttachmentPolicy.MIME_JPEG,
                ImageAttachmentPolicy.MIME_PNG,
                ImageAttachmentPolicy.MIME_WEBP
        });
        return intent;
    }

    public static void prepareImageFromUriAsync(
            @NonNull Context context,
            @NonNull Uri uri,
            @NonNull Callback callback
    ) {
        Context appCtx = context.getApplicationContext();
        IO_EXECUTOR.execute(() -> {
            ContentResolver cr = appCtx.getContentResolver();
            String displayName = queryDisplayName(cr, uri, "photo.jpg");
            try {
                int orientationDegrees = readExifRotationDegrees(cr, uri);

                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream is = cr.openInputStream(uri)) {
                    if (is == null) {
                        postError(callback, appCtx.getString(R.string.notes_photo_err_failed));
                        return;
                    }
                    BitmapFactory.decodeStream(is, null, bounds);
                }

                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    postError(callback, appCtx.getString(R.string.notes_photo_err_failed));
                    return;
                }

                BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
                decodeOpts.inSampleSize = ImageAttachmentPolicy.computeInSampleSize(
                        bounds.outWidth, bounds.outHeight, ImageAttachmentPolicy.MAX_EDGE_PX);
                Bitmap sampled;
                try (InputStream is = cr.openInputStream(uri)) {
                    if (is == null) {
                        postError(callback, appCtx.getString(R.string.notes_photo_err_failed));
                        return;
                    }
                    sampled = BitmapFactory.decodeStream(is, null, decodeOpts);
                }
                if (sampled == null) {
                    postError(callback, appCtx.getString(R.string.notes_photo_err_failed));
                    return;
                }

                Bitmap oriented = applyRotationIfNeeded(sampled, orientationDegrees);
                PreparedImage prepared = compressAndBuildPreparedImage(appCtx, displayName, oriented);
                if (oriented != sampled) {
                    sampled.recycle();
                }
                if (prepared == null) {
                    postError(callback, appCtx.getString(R.string.notes_photo_err_failed));
                    return;
                }
                MAIN_HANDLER.post(() -> callback.onSuccess(prepared));
            } catch (Exception e) {
                postError(callback, appCtx.getString(R.string.notes_photo_err_failed));
            }
        });
    }

    public static void renderScannedPdfFirstPageAsync(
            @NonNull Context context,
            @NonNull Uri uri,
            @Nullable String displayName,
            @NonNull Callback callback
    ) {
        Context appCtx = context.getApplicationContext();
        String safeName = (displayName != null && !displayName.trim().isEmpty())
                ? displayName.trim()
                : queryDisplayName(appCtx.getContentResolver(), uri, "document.pdf");
        IO_EXECUTOR.execute(() -> {
            ParcelFileDescriptor pfd = null;
            PdfRenderer renderer = null;
            PdfRenderer.Page page = null;
            try {
                pfd = appCtx.getContentResolver().openFileDescriptor(uri, "r");
                if (pfd == null) {
                    postError(callback, appCtx.getString(R.string.doc_err_no_text));
                    return;
                }
                renderer = new PdfRenderer(pfd);
                if (renderer.getPageCount() <= 0) {
                    postError(callback, appCtx.getString(R.string.doc_err_no_text));
                    return;
                }
                page = renderer.openPage(0);
                int[] dims = ImageAttachmentPolicy.computeScaledDimensions(
                        page.getWidth() * 2,
                        page.getHeight() * 2,
                        ImageAttachmentPolicy.MAX_EDGE_PX);
                int w = Math.max(1, dims[0]);
                int h = Math.max(1, dims[1]);

                Bitmap pageBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                pageBitmap.eraseColor(Color.WHITE);
                page.render(pageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);

                PreparedImage prepared = compressAndBuildPreparedImage(appCtx, safeName, pageBitmap);
                if (prepared == null) {
                    postError(callback, appCtx.getString(R.string.doc_err_no_text));
                    return;
                }
                MAIN_HANDLER.post(() -> callback.onSuccess(prepared));
            } catch (Exception e) {
                postError(callback, appCtx.getString(R.string.doc_err_no_text));
            } finally {
                if (page != null) {
                    try { page.close(); } catch (Exception ignored) {}
                }
                if (renderer != null) {
                    try { renderer.close(); } catch (Exception ignored) {}
                }
                if (pfd != null) {
                    try { pfd.close(); } catch (Exception ignored) {}
                }
            }
        });
    }

    @Nullable
    private static PreparedImage compressAndBuildPreparedImage(
            @NonNull Context appCtx,
            @NonNull String displayName,
            @NonNull Bitmap source
    ) {
        int[] targetDims = ImageAttachmentPolicy.computeScaledDimensions(
                source.getWidth(), source.getHeight(), ImageAttachmentPolicy.MAX_EDGE_PX);
        int dstW = Math.max(1, targetDims[0]);
        int dstH = Math.max(1, targetDims[1]);

        Bitmap scaled = (source.getWidth() == dstW && source.getHeight() == dstH)
                ? source
                : Bitmap.createScaledBitmap(source, dstW, dstH, true);

        // Flatten onto opaque white RGB bitmap so transparent PNGs/PDF pages encode cleanly
        // without alpha artifacts and without carrying over source EXIF metadata.
        Bitmap cleanRgb = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(cleanRgb);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(scaled, 0f, 0f, null);

        if (scaled != source) {
            scaled.recycle();
        }
        if (source != cleanRgb) {
            source.recycle();
        }

        byte[] encoded = null;
        for (int quality : JPEG_QUALITIES) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            cleanRgb.compress(Bitmap.CompressFormat.JPEG, quality, baos);
            byte[] candidate = baos.toByteArray();
            if (candidate.length <= ImageAttachmentPolicy.MAX_ENCODED_JPEG_BYTES) {
                encoded = candidate;
                break;
            }
        }

        if (encoded == null
                || !ImageAttachmentPolicy.validateEncodedImage(encoded, ImageAttachmentPolicy.MIME_JPEG)) {
            cleanRgb.recycle();
            return null;
        }

        String base64 = Base64.encodeToString(encoded, Base64.NO_WRAP);
        if (base64.length() > ImageAttachmentPolicy.MAX_BASE64_CHARS) {
            cleanRgb.recycle();
            return null;
        }

        return new PreparedImage(
                displayName,
                base64,
                ImageAttachmentPolicy.MIME_JPEG,
                cleanRgb,
                encoded.length
        );
    }

    private static int readExifRotationDegrees(@NonNull ContentResolver cr, @NonNull Uri uri) {
        try (InputStream is = cr.openInputStream(uri)) {
            if (is == null) return 0;
            ExifInterface exif = new ExifInterface(is);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (Exception ignored) {
            return 0;
        }
    }

    @NonNull
    private static Bitmap applyRotationIfNeeded(@NonNull Bitmap src, int degrees) {
        if (degrees == 0) return src;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), matrix, true);
    }

    @NonNull
    private static String queryDisplayName(
            @NonNull ContentResolver cr,
            @NonNull Uri uri,
            @NonNull String fallback
    ) {
        try (Cursor cursor = cr.query(
                uri, new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = cursor.getString(idx);
                    if (name != null && !name.trim().isEmpty()) {
                        return name.trim();
                    }
                }
            }
        } catch (Exception ignored) {
            // Fall back to URI last segment
        }
        String last = uri.getLastPathSegment();
        return (last != null && !last.trim().isEmpty()) ? last.trim() : fallback;
    }

    private static void postError(@NonNull Callback callback, @NonNull String message) {
        MAIN_HANDLER.post(() -> callback.onError(message));
    }
}
