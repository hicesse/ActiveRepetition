package com.hicesse.activerepetition.data;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.domain.CardImagePathPolicy;
import com.hicesse.activerepetition.domain.ImageAttachmentPolicy;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Private on-device JPEG store for flashcard illustrations (S4, $0 / zero Firebase Storage).
 * Files are stored inside {@code filesDir/card_images/} (excluded from cloud backup/D2D),
 * scoped per UID + card ID via {@link CardImagePathPolicy}, and compressed with EXIF stripped.
 */
public final class CardImageStore {

    private static final String DIR_CARD_IMAGES = "card_images";
    private static final int[] JPEG_QUALITIES = new int[] { 80, 68, 55, 42 };

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ar-card-img-io");
        t.setDaemon(true);
        return t;
    });
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface Callback<T> {
        void onComplete(@Nullable T result);
    }

    public static final class PreparedCardImage {
        @NonNull private final byte[] jpegBytes;
        @NonNull private final Bitmap previewBitmap;

        public PreparedCardImage(@NonNull byte[] jpegBytes, @NonNull Bitmap previewBitmap) {
            this.jpegBytes = jpegBytes;
            this.previewBitmap = previewBitmap;
        }

        @NonNull public byte[] getJpegBytes() { return jpegBytes; }

        @NonNull public Bitmap getPreviewBitmap() { return previewBitmap; }
    }

    private CardImageStore() {}

    @NonNull
    private static File ensureDir(@NonNull Context context) {
        File dir = new File(context.getApplicationContext().getFilesDir(), DIR_CARD_IMAGES);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    @Nullable
    private static File resolveSafeFile(
            @NonNull Context context,
            @Nullable String uid,
            @Nullable String taskId
    ) {
        String safeName = CardImagePathPolicy.buildSafeFileName(uid, taskId);
        if (safeName == null) {
            return null;
        }
        return new File(ensureDir(context), safeName);
    }

    public static boolean hasImage(
            @NonNull Context context,
            @Nullable String uid,
            @Nullable String taskId
    ) {
        File f = resolveSafeFile(context, uid, taskId);
        return f != null && f.isFile() && f.length() > 0;
    }

    public static void prepareFromUriAsync(
            @NonNull Context context,
            @NonNull Uri uri,
            @NonNull Callback<PreparedCardImage> callback
    ) {
        Context appCtx = context.getApplicationContext();
        IO_EXECUTOR.execute(() -> {
            ContentResolver cr = appCtx.getContentResolver();
            try {
                int orientationDegrees = readExifRotationDegrees(cr, uri);

                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream is = cr.openInputStream(uri)) {
                    if (is == null) {
                        postResult(callback, null);
                        return;
                    }
                    BitmapFactory.decodeStream(is, null, bounds);
                }

                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    postResult(callback, null);
                    return;
                }

                BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
                decodeOpts.inSampleSize = ImageAttachmentPolicy.computeInSampleSize(
                        bounds.outWidth, bounds.outHeight, CardImagePathPolicy.MAX_CARD_IMAGE_EDGE_PX);
                Bitmap sampled;
                try (InputStream is = cr.openInputStream(uri)) {
                    if (is == null) {
                        postResult(callback, null);
                        return;
                    }
                    sampled = BitmapFactory.decodeStream(is, null, decodeOpts);
                }
                if (sampled == null) {
                    postResult(callback, null);
                    return;
                }

                Bitmap oriented = applyRotationIfNeeded(sampled, orientationDegrees);
                int[] dims = ImageAttachmentPolicy.computeScaledDimensions(
                        oriented.getWidth(),
                        oriented.getHeight(),
                        CardImagePathPolicy.MAX_CARD_IMAGE_EDGE_PX);
                int dstW = Math.max(1, dims[0]);
                int dstH = Math.max(1, dims[1]);

                Bitmap scaled = (oriented.getWidth() == dstW && oriented.getHeight() == dstH)
                        ? oriented
                        : Bitmap.createScaledBitmap(oriented, dstW, dstH, true);

                Bitmap cleanRgb = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(cleanRgb);
                canvas.drawColor(Color.WHITE);
                canvas.drawBitmap(scaled, 0f, 0f, null);

                if (scaled != oriented) scaled.recycle();
                if (oriented != sampled) sampled.recycle();
                if (oriented != cleanRgb) oriented.recycle();

                byte[] encoded = null;
                for (int quality : JPEG_QUALITIES) {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    cleanRgb.compress(Bitmap.CompressFormat.JPEG, quality, baos);
                    byte[] candidate = baos.toByteArray();
                    if (candidate.length <= CardImagePathPolicy.MAX_CARD_IMAGE_BYTES
                            && ImageAttachmentPolicy.validateEncodedImage(
                                    candidate, ImageAttachmentPolicy.MIME_JPEG)) {
                        encoded = candidate;
                        break;
                    }
                }

                if (encoded == null) {
                    cleanRgb.recycle();
                    postResult(callback, null);
                    return;
                }

                postResult(callback, new PreparedCardImage(encoded, cleanRgb));
            } catch (Exception e) {
                postResult(callback, null);
            }
        });
    }

    public static boolean saveBytes(
            @NonNull Context context,
            @Nullable String uid,
            @Nullable String taskId,
            @NonNull byte[] jpegBytes
    ) {
        if (jpegBytes.length == 0
                || jpegBytes.length > CardImagePathPolicy.MAX_CARD_IMAGE_BYTES
                || !ImageAttachmentPolicy.validateEncodedImage(
                        jpegBytes, ImageAttachmentPolicy.MIME_JPEG)) {
            return false;
        }
        File target = resolveSafeFile(context, uid, taskId);
        if (target == null) {
            return false;
        }
        File temp = new File(target.getParentFile(), target.getName() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(temp)) {
            fos.write(jpegBytes);
            fos.flush();
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            temp.delete();
            return false;
        }
        if (target.exists() && !target.delete()) {
            //noinspection ResultOfMethodCallIgnored
            temp.delete();
            return false;
        }
        return temp.renameTo(target);
    }

    public static void loadBitmapAsync(
            @NonNull Context context,
            @Nullable String uid,
            @Nullable String taskId,
            int targetMaxEdgePx,
            @NonNull Callback<Bitmap> callback
    ) {
        Context appCtx = context.getApplicationContext();
        int cap = targetMaxEdgePx > 0 ? targetMaxEdgePx : CardImagePathPolicy.MAX_CARD_IMAGE_EDGE_PX;
        IO_EXECUTOR.execute(() -> {
            File file = resolveSafeFile(appCtx, uid, taskId);
            if (file == null || !file.isFile() || file.length() <= 0) {
                postResult(callback, null);
                return;
            }
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    postResult(callback, null);
                    return;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = ImageAttachmentPolicy.computeInSampleSize(
                        bounds.outWidth, bounds.outHeight, cap);
                Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
                postResult(callback, bmp);
            } catch (Exception e) {
                postResult(callback, null);
            }
        });
    }

    public static void deleteImage(
            @NonNull Context context,
            @Nullable String uid,
            @Nullable String taskId
    ) {
        File file = resolveSafeFile(context, uid, taskId);
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    public static void clearAllForUser(@NonNull Context context, @Nullable String uid) {
        if (!CardImagePathPolicy.isSafeIdentifier(uid)) {
            return;
        }
        File dir = new File(context.getApplicationContext().getFilesDir(), DIR_CARD_IMAGES);
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (f.isFile() && CardImagePathPolicy.matchesUserPrefix(f.getName(), uid)) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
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

    private static <T> void postResult(@NonNull Callback<T> callback, @Nullable T value) {
        MAIN_HANDLER.post(() -> callback.onComplete(value));
    }
}
