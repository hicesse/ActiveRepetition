package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.ImageAttachmentPolicy;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ImageAttachmentPolicyTest {

    @Test
    public void scaleDimensionsPreservesAspectRatioWithoutUpscaling() {
        assertArrayEquals(new int[] { 1280, 960 },
                ImageAttachmentPolicy.computeScaledDimensions(4000, 3000, 1280));
        assertArrayEquals(new int[] { 720, 1280 },
                ImageAttachmentPolicy.computeScaledDimensions(1440, 2560, 1280));
        assertArrayEquals(new int[] { 800, 600 },
                ImageAttachmentPolicy.computeScaledDimensions(800, 600, 1280));
        assertArrayEquals(new int[] { 0, 0 },
                ImageAttachmentPolicy.computeScaledDimensions(0, 600, 1280));
    }

    @Test
    public void inSampleSizeComputesPowerOfTwo() {
        assertEquals(1, ImageAttachmentPolicy.computeInSampleSize(1200, 900, 1280));
        assertEquals(2, ImageAttachmentPolicy.computeInSampleSize(4000, 3000, 1280));
        assertEquals(4, ImageAttachmentPolicy.computeInSampleSize(8000, 6000, 1280));
    }

    @Test
    public void mimeAndSignatureValidationAcceptValidImagesAndRejectSpoofs() {
        assertTrue(ImageAttachmentPolicy.isAllowedImageMime("image/jpeg"));
        assertTrue(ImageAttachmentPolicy.isAllowedImageMime(" IMAGE/PNG "));
        assertTrue(ImageAttachmentPolicy.isAllowedImageMime("image/webp"));
        assertFalse(ImageAttachmentPolicy.isAllowedImageMime("image/svg+xml"));

        byte[] jpegHeader = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0 };
        byte[] pngHeader = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };
        byte[] webpHeader = new byte[] { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P' };
        byte[] textPayload = "not an image".getBytes();

        assertTrue(ImageAttachmentPolicy.validateEncodedImage(jpegHeader, "image/jpeg"));
        assertTrue(ImageAttachmentPolicy.validateEncodedImage(pngHeader, "image/png"));
        assertTrue(ImageAttachmentPolicy.validateEncodedImage(webpHeader, "image/webp"));
        assertFalse(ImageAttachmentPolicy.validateEncodedImage(textPayload, "image/jpeg"));
        assertFalse(ImageAttachmentPolicy.validateEncodedImage(new byte[0], "image/jpeg"));

        byte[] oversized = new byte[ImageAttachmentPolicy.MAX_ENCODED_JPEG_BYTES + 16];
        oversized[0] = (byte) 0xFF;
        oversized[1] = (byte) 0xD8;
        oversized[2] = (byte) 0xFF;
        assertFalse(ImageAttachmentPolicy.validateEncodedImage(oversized, "image/jpeg"));
    }
}
