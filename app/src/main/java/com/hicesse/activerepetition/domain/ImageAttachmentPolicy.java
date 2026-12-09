package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Pure-Java validation, scaling, and signature rules for multimodal study photo attachments (S2).
 */
public final class ImageAttachmentPolicy {

    public static final int MAX_EDGE_PX = 1280;
    public static final int MAX_ENCODED_JPEG_BYTES = 600 * 1024;
    public static final int MAX_BASE64_CHARS = 900_000;
    public static final String MIME_JPEG = "image/jpeg";
    public static final String MIME_PNG = "image/png";
    public static final String MIME_WEBP = "image/webp";

    private ImageAttachmentPolicy() {}

    /**
     * Scales source dimensions to fit inside {@code maxEdge} while preserving aspect ratio
     * and never upscaling images smaller than {@code maxEdge}.
     */
    @NonNull
    public static int[] computeScaledDimensions(int srcW, int srcH, int maxEdge) {
        if (srcW <= 0 || srcH <= 0 || maxEdge <= 0) {
            return new int[] { 0, 0 };
        }
        int longest = Math.max(srcW, srcH);
        if (longest <= maxEdge) {
            return new int[] { srcW, srcH };
        }
        double scale = (double) maxEdge / (double) longest;
        int outW = Math.max(1, (int) Math.round(srcW * scale));
        int outH = Math.max(1, (int) Math.round(srcH * scale));
        return new int[] { outW, outH };
    }

    /**
     * Computes power-of-two subsampling factor for {@code BitmapFactory.Options.inSampleSize}.
     */
    public static int computeInSampleSize(int srcW, int srcH, int maxEdge) {
        int inSampleSize = 1;
        if (srcW <= 0 || srcH <= 0 || maxEdge <= 0) {
            return inSampleSize;
        }
        if (srcW > maxEdge || srcH > maxEdge) {
            int halfW = srcW / 2;
            int halfH = srcH / 2;
            while (Math.max(halfW / inSampleSize, halfH / inSampleSize) >= maxEdge) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    public static boolean isAllowedImageMime(@Nullable String mimeType) {
        if (mimeType == null) return false;
        String lower = mimeType.trim().toLowerCase(Locale.ROOT);
        return MIME_JPEG.equals(lower) || MIME_PNG.equals(lower) || MIME_WEBP.equals(lower);
    }

    /**
     * Validates non-empty payload, maximum encoded byte budget, MIME allowlist, and magic header.
     */
    public static boolean validateEncodedImage(
            @Nullable byte[] bytes,
            @Nullable String mimeType
    ) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_ENCODED_JPEG_BYTES) {
            return false;
        }
        if (!isAllowedImageMime(mimeType)) {
            return false;
        }
        String lower = mimeType.trim().toLowerCase(Locale.ROOT);
        if (MIME_JPEG.equals(lower)) {
            return bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;
        }
        if (MIME_PNG.equals(lower)) {
            return bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 0x50
                    && bytes[2] == 0x4E
                    && bytes[3] == 0x47;
        }
        if (MIME_WEBP.equals(lower)) {
            return bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
        return false;
    }
}
