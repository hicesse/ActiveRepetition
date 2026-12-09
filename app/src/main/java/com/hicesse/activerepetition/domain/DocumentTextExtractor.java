package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Pure-Java security-hardened text extractor for lecture notes and card definitions.
 * Supports .txt, .md, .docx, .pptx, and text-based .pdf files without external dependencies.
 *
 * <p>Security controls enforced before/during parsing:
 * <ul>
 *   <li>Raw file size cap ({@link #MAX_RAW_FILE_BYTES} = 10 MiB)</li>
 *   <li>Magic-byte verification matching extension/MIME metadata</li>
 *   <li>ZIP entry count limit ({@link #MAX_ZIP_ENTRIES}), path-traversal skip, strict entry allowlist</li>
 *   <li>Decompression bomb limits (2 MiB/entry, 4 MiB total uncompressed) on actual inflated bytes</li>
 *   <li>Non-validating XML tag scanner immune to XXE / external DTD / Billion Laughs</li>
 *   <li>Encrypted PDF rejection (/Encrypt) and bounded FlateDecode stream inflation</li>
 * </ul>
 */
public final class DocumentTextExtractor {

    public static final int MAX_RAW_FILE_BYTES = 10 * 1024 * 1024;
    public static final int MAX_ZIP_ENTRIES = 500;
    public static final int MAX_INFLATED_BYTES_PER_ENTRY = 2 * 1024 * 1024;
    public static final int MAX_TOTAL_UNCOMPRESSED_BYTES = 4 * 1024 * 1024;
    public static final int MAX_PDF_STREAMS = 120;
    public static final int DEFAULT_MAX_CHARS = 5000;

    private static final Pattern PPTX_SLIDE_PATTERN =
            Pattern.compile("^ppt/slides/slide(\\d+)\\.xml$");
    private static final Pattern PDF_ENCRYPT_PATTERN =
            Pattern.compile("/Encrypt(?![A-Za-z0-9_])");

    public enum FileKind {
        TXT,
        MARKDOWN,
        DOCX,
        PPTX,
        PDF,
        UNSUPPORTED
    }

    public enum ErrorCode {
        NONE,
        UNSUPPORTED_TYPE,
        FILE_TOO_LARGE,
        INVALID_FILE_SIGNATURE,
        UNSAFE_ARCHIVE,
        ENCRYPTED_PDF,
        NO_EXTRACTABLE_TEXT,
        PARSE_FAILED
    }

    public static final class ExtractionResult {
        private final boolean success;
        @NonNull private final ErrorCode errorCode;
        @NonNull private final FileKind fileKind;
        @NonNull private final String text;
        private final int originalCharCount;
        private final boolean truncated;
        @NonNull private final String detailMessage;

        private ExtractionResult(
                boolean success,
                @NonNull ErrorCode errorCode,
                @NonNull FileKind fileKind,
                @NonNull String text,
                int originalCharCount,
                boolean truncated,
                @NonNull String detailMessage
        ) {
            this.success = success;
            this.errorCode = errorCode;
            this.fileKind = fileKind;
            this.text = text;
            this.originalCharCount = originalCharCount;
            this.truncated = truncated;
            this.detailMessage = detailMessage;
        }

        @NonNull
        public static ExtractionResult ok(
                @NonNull FileKind fileKind,
                @NonNull String text,
                int originalCharCount,
                boolean truncated
        ) {
            return new ExtractionResult(
                    true, ErrorCode.NONE, fileKind, text, originalCharCount, truncated, "");
        }

        @NonNull
        public static ExtractionResult fail(
                @NonNull ErrorCode errorCode,
                @NonNull FileKind fileKind,
                @NonNull String detailMessage
        ) {
            return new ExtractionResult(
                    false, errorCode, fileKind, "", 0, false, detailMessage);
        }

        public boolean isSuccess() { return success; }

        @NonNull public ErrorCode getErrorCode() { return errorCode; }

        @NonNull public FileKind getFileKind() { return fileKind; }

        @NonNull public String getText() { return text; }

        public int getOriginalCharCount() { return originalCharCount; }

        public boolean isTruncated() { return truncated; }

        @NonNull public String getDetailMessage() { return detailMessage; }
    }

    private static final class UnsafeArchiveException extends Exception {
        UnsafeArchiveException(@NonNull String message) {
            super(message);
        }
    }

    private DocumentTextExtractor() {}

    /**
     * Resolves file kind ONLY when both filename/MIME metadata and leading magic bytes agree.
     */
    @NonNull
    public static FileKind detectKind(
            @Nullable String fileName,
            @Nullable String mimeType,
            @NonNull byte[] header
    ) {
        FileKind candidate = resolveCandidateKind(fileName, mimeType);
        if (candidate == FileKind.UNSUPPORTED) {
            return FileKind.UNSUPPORTED;
        }
        return hasValidSignature(candidate, header) ? candidate : FileKind.UNSUPPORTED;
    }

    @NonNull
    public static ExtractionResult extract(
            @Nullable InputStream input,
            @Nullable String fileName,
            @Nullable String mimeType,
            int maxChars
    ) {
        FileKind candidate = resolveCandidateKind(fileName, mimeType);
        if (candidate == FileKind.UNSUPPORTED) {
            return ExtractionResult.fail(
                    ErrorCode.UNSUPPORTED_TYPE,
                    FileKind.UNSUPPORTED,
                    "Unsupported file type.");
        }
        if (input == null) {
            return ExtractionResult.fail(
                    ErrorCode.PARSE_FAILED,
                    candidate,
                    "Could not open document stream.");
        }

        byte[] raw;
        try {
            raw = readBoundedRawBytes(input, MAX_RAW_FILE_BYTES);
        } catch (UnsafeArchiveException e) {
            return ExtractionResult.fail(ErrorCode.FILE_TOO_LARGE, candidate, e.getMessage());
        } catch (IOException e) {
            return ExtractionResult.fail(
                    ErrorCode.PARSE_FAILED, candidate, "Failed while reading document bytes.");
        }

        if ((candidate == FileKind.TXT || candidate == FileKind.MARKDOWN) && raw.length == 0) {
            return ExtractionResult.fail(
                    ErrorCode.NO_EXTRACTABLE_TEXT, candidate, "Document contains no text.");
        }

        if (!hasValidSignature(candidate, raw)) {
            return ExtractionResult.fail(
                    ErrorCode.INVALID_FILE_SIGNATURE,
                    candidate,
                    "File content does not match its declared document type.");
        }

        String extracted;
        try {
            switch (candidate) {
                case TXT:
                case MARKDOWN:
                    extracted = decodePlainText(raw);
                    break;
                case DOCX:
                    extracted = extractDocxText(raw);
                    break;
                case PPTX:
                    extracted = extractPptxText(raw);
                    break;
                case PDF:
                    extracted = extractPdfText(raw);
                    break;
                default:
                    return ExtractionResult.fail(
                            ErrorCode.UNSUPPORTED_TYPE, FileKind.UNSUPPORTED, "Unsupported type.");
            }
        } catch (UnsafeArchiveException e) {
            String msg = e.getMessage() != null ? e.getMessage() : "Unsafe archive limits exceeded.";
            if ("ENCRYPTED_PDF".equals(msg)) {
                return ExtractionResult.fail(
                        ErrorCode.ENCRYPTED_PDF, candidate, "Password-protected PDFs are not supported.");
            }
            return ExtractionResult.fail(ErrorCode.UNSAFE_ARCHIVE, candidate, msg);
        } catch (IOException e) {
            return ExtractionResult.fail(
                    ErrorCode.PARSE_FAILED, candidate, "Malformed document container.");
        }

        String normalized = normalizeExtractedText(extracted);
        if (normalized.isEmpty()) {
            return ExtractionResult.fail(
                    ErrorCode.NO_EXTRACTABLE_TEXT,
                    candidate,
                    "No selectable text was found in this file.");
        }

        int effectiveMax = maxChars > 0 ? maxChars : DEFAULT_MAX_CHARS;
        int originalLen = normalized.length();
        boolean truncated = originalLen > effectiveMax;
        String finalText = truncated ? normalized.substring(0, effectiveMax).trim() : normalized;
        return ExtractionResult.ok(candidate, finalText, originalLen, truncated);
    }

    @NonNull
    private static FileKind resolveCandidateKind(
            @Nullable String fileName,
            @Nullable String mimeType
    ) {
        if (fileName != null) {
            String lowerName = fileName.trim().toLowerCase(Locale.ROOT);
            int dot = lowerName.lastIndexOf('.');
            if (dot >= 0 && dot < lowerName.length() - 1) {
                String ext = lowerName.substring(dot + 1);
                switch (ext) {
                    case "txt":
                        return FileKind.TXT;
                    case "md":
                    case "markdown":
                        return FileKind.MARKDOWN;
                    case "docx":
                        return FileKind.DOCX;
                    case "pptx":
                        return FileKind.PPTX;
                    case "pdf":
                        return FileKind.PDF;
                    default:
                        return FileKind.UNSUPPORTED;
                }
            }
        }
        if (mimeType != null) {
            String lowerMime = mimeType.trim().toLowerCase(Locale.ROOT);
            if ("application/pdf".equals(lowerMime)) return FileKind.PDF;
            if ("application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(lowerMime)) {
                return FileKind.DOCX;
            }
            if ("application/vnd.openxmlformats-officedocument.presentationml.presentation".equals(lowerMime)) {
                return FileKind.PPTX;
            }
            if ("text/markdown".equals(lowerMime) || "text/x-markdown".equals(lowerMime)) {
                return FileKind.MARKDOWN;
            }
            if ("text/plain".equals(lowerMime)) {
                return FileKind.TXT;
            }
        }
        return FileKind.UNSUPPORTED;
    }

    private static boolean hasValidSignature(
            @NonNull FileKind kind,
            @NonNull byte[] header
    ) {
        switch (kind) {
            case DOCX:
            case PPTX:
                return header.length >= 4
                        && header[0] == 0x50 && header[1] == 0x4B
                        && ((header[2] == 0x03 && header[3] == 0x04)
                                || (header[2] == 0x05 && header[3] == 0x06));
            case PDF:
                int limit = Math.min(header.length, 16);
                for (int i = 0; i <= limit - 5; i++) {
                    if (header[i] == '%'
                            && header[i + 1] == 'P'
                            && header[i + 2] == 'D'
                            && header[i + 3] == 'F'
                            && header[i + 4] == '-') {
                        return true;
                    }
                }
                return false;
            case TXT:
            case MARKDOWN:
                return isLikelyPlainText(header);
            default:
                return false;
        }
    }

    private static boolean isLikelyPlainText(@NonNull byte[] bytes) {
        if (bytes.length == 0) return false;
        int start = 0;
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF) {
            start = 3;
        }
        if (bytes.length - start >= 4) {
            int b0 = bytes[start] & 0xFF;
            int b1 = bytes[start + 1] & 0xFF;
            int b2 = bytes[start + 2] & 0xFF;
            int b3 = bytes[start + 3] & 0xFF;
            if ((b0 == 0x89 && b1 == 'P' && b2 == 'N' && b3 == 'G')
                    || (b0 == 0x7F && b1 == 'E' && b2 == 'L' && b3 == 'F')
                    || (b0 == 'P' && b1 == 'K' && b2 == 0x03 && b3 == 0x04)
                    || (b0 == '%' && b1 == 'P' && b2 == 'D' && b3 == 'F')) {
                return false;
            }
        }
        int controlCount = 0;
        int sampleLen = Math.min(bytes.length, 4096);
        for (int i = start; i < sampleLen; i++) {
            int b = bytes[i] & 0xFF;
            if (b == 0x00) {
                return false;
            }
            if (b < 0x20 && b != '\n' && b != '\r' && b != '\t') {
                controlCount++;
            }
        }
        int inspected = Math.max(1, sampleLen - start);
        if ((controlCount * 100) / inspected > 15) {
            return false;
        }
        // Validate strict UTF-8 encoding on the file payload
        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, start, bytes.length - start));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    @NonNull
    private static byte[] readBoundedRawBytes(@NonNull InputStream input, int maxBytes)
            throws IOException, UnsafeArchiveException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buf)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new UnsafeArchiveException("File exceeds 10 MiB size limit.");
            }
            out.write(buf, 0, read);
        }
        return out.toByteArray();
    }

    @NonNull
    private static String decodePlainText(@NonNull byte[] raw) {
        int start = 0;
        if (raw.length >= 3
                && (raw[0] & 0xFF) == 0xEF
                && (raw[1] & 0xFF) == 0xBB
                && (raw[2] & 0xFF) == 0xBF) {
            start = 3;
        }
        return new String(raw, start, raw.length - start, StandardCharsets.UTF_8);
    }

    private static boolean isUnsafeZipPath(@Nullable String name) {
        if (name == null || name.isEmpty()) return true;
        String norm = name.replace('\\', '/');
        if (norm.startsWith("/")) return true;
        String[] parts = norm.split("/");
        for (String p : parts) {
            if ("..".equals(p)) return true;
        }
        return false;
    }

    @NonNull
    private static byte[] readBoundedZipEntry(
            @NonNull ZipInputStream zis,
            int maxEntryBytes,
            int remainingTotalBytes
    ) throws IOException, UnsafeArchiveException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int entryRead = 0;
        int n;
        while ((n = zis.read(buf)) != -1) {
            entryRead += n;
            if (entryRead > maxEntryBytes || entryRead > remainingTotalBytes) {
                throw new UnsafeArchiveException("Archive uncompressed content exceeds safety limits.");
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    @NonNull
    private static String extractDocxText(@NonNull byte[] zipBytes)
            throws IOException, UnsafeArchiveException {
        String documentXml = null;
        int entryCount = 0;
        int totalUncompressed = 0;

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw new UnsafeArchiveException("Archive contains too many entries.");
                }
                String name = entry.getName();
                if (entry.isDirectory() || isUnsafeZipPath(name)) {
                    zis.closeEntry();
                    continue;
                }
                String norm = name.replace('\\', '/');
                if ("word/document.xml".equals(norm)) {
                    byte[] xmlBytes = readBoundedZipEntry(
                            zis,
                            MAX_INFLATED_BYTES_PER_ENTRY,
                            MAX_TOTAL_UNCOMPRESSED_BYTES - totalUncompressed);
                    totalUncompressed += xmlBytes.length;
                    documentXml = new String(xmlBytes, StandardCharsets.UTF_8);
                    zis.closeEntry();
                    break;
                }
                zis.closeEntry();
            }
        }

        if (documentXml == null) {
            return "";
        }
        return extractXmlTextSafe(documentXml, "w:t", "w:p", "w:br", "w:tab", "w:cr", "w:tr");
    }

    @NonNull
    private static String extractPptxText(@NonNull byte[] zipBytes)
            throws IOException, UnsafeArchiveException {
        Map<Integer, String> slides = new TreeMap<>();
        int entryCount = 0;
        int totalUncompressed = 0;

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw new UnsafeArchiveException("Archive contains too many entries.");
                }
                String name = entry.getName();
                if (entry.isDirectory() || isUnsafeZipPath(name)) {
                    zis.closeEntry();
                    continue;
                }
                String norm = name.replace('\\', '/');
                Matcher m = PPTX_SLIDE_PATTERN.matcher(norm);
                if (m.matches()) {
                    int slideNum = Integer.parseInt(m.group(1));
                    byte[] xmlBytes = readBoundedZipEntry(
                            zis,
                            MAX_INFLATED_BYTES_PER_ENTRY,
                            MAX_TOTAL_UNCOMPRESSED_BYTES - totalUncompressed);
                    totalUncompressed += xmlBytes.length;
                    String slideXml = new String(xmlBytes, StandardCharsets.UTF_8);
                    String slideText = normalizeExtractedText(
                            extractXmlTextSafe(slideXml, "a:t", "a:p", "a:br", "a:tab", "", ""));
                    if (!slideText.isEmpty()) {
                        slides.put(slideNum, slideText);
                    }
                }
                zis.closeEntry();
            }
        }

        if (slides.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, String> e : slides.entrySet()) {
            if (sb.length() > 0) {
                sb.append("\n\n");
            }
            sb.append("Slide ").append(e.getKey()).append(":\n").append(e.getValue());
        }
        return sb.toString();
    }

    /**
     * Pure non-validating XML text extractor that completely skips DTD / ENTITY declarations
     * (zero filesystem/network access, immune to XXE and entity expansion attacks).
     */
    @NonNull
    private static String extractXmlTextSafe(
            @NonNull String xml,
            @NonNull String textTag,
            @NonNull String paraTag,
            @NonNull String breakTag,
            @NonNull String tabTag,
            @NonNull String crTag,
            @NonNull String rowTag
    ) {
        StringBuilder out = new StringBuilder();
        boolean inTextTag = false;
        int i = 0;
        int len = xml.length();

        while (i < len) {
            char c = xml.charAt(i);
            if (c == '<') {
                // Handle comments <!-- ... -->
                if (xml.startsWith("<!--", i)) {
                    int endComment = xml.indexOf("-->", i + 4);
                    i = endComment >= 0 ? endComment + 3 : len;
                    continue;
                }
                // Handle CDATA inside active text tags
                if (xml.startsWith("<![CDATA[", i)) {
                    int endCdata = xml.indexOf("]]>", i + 9);
                    if (endCdata >= 0) {
                        if (inTextTag) {
                            out.append(xml, i + 9, endCdata);
                        }
                        i = endCdata + 3;
                    } else {
                        i = len;
                    }
                    continue;
                }
                // Skip <!DOCTYPE ... [ ... ]> or any <! ... > declaration without entity expansion
                if (xml.startsWith("<!", i)) {
                    i = skipXmlDeclaration(xml, i + 2);
                    continue;
                }
                // Skip <? ... ?> processing instructions
                if (xml.startsWith("<?", i)) {
                    int endPi = xml.indexOf("?>", i + 2);
                    i = endPi >= 0 ? endPi + 2 : len;
                    continue;
                }

                int endTag = findTagClose(xml, i + 1);
                if (endTag < 0) {
                    break;
                }
                String inner = xml.substring(i + 1, endTag).trim();
                boolean isClosing = inner.startsWith("/");
                boolean isSelfClosing = !isClosing && inner.endsWith("/");
                String tagName = extractTagName(inner, isClosing, isSelfClosing);

                if (isClosing) {
                    if (tagName.equals(textTag)) {
                        inTextTag = false;
                    } else if (tagName.equals(paraTag) || (!rowTag.isEmpty() && tagName.equals(rowTag))) {
                        out.append('\n');
                    }
                } else {
                    if (tagName.equals(textTag) && !isSelfClosing) {
                        inTextTag = true;
                    } else if (tagName.equals(breakTag) || (!crTag.isEmpty() && tagName.equals(crTag))) {
                        out.append('\n');
                    } else if (!tabTag.isEmpty() && tagName.equals(tabTag)) {
                        out.append(' ');
                    }
                }
                i = endTag + 1;
            } else {
                int nextLt = xml.indexOf('<', i);
                int end = nextLt >= 0 ? nextLt : len;
                if (inTextTag) {
                    out.append(decodeStandardXmlEntities(xml.substring(i, end)));
                }
                i = end;
            }
        }
        return out.toString();
    }

    private static int skipXmlDeclaration(@NonNull String xml, int pos) {
        int bracketDepth = 0;
        boolean inQuote = false;
        char quoteChar = 0;
        int len = xml.length();
        for (int i = pos; i < len; i++) {
            char ch = xml.charAt(i);
            if (inQuote) {
                if (ch == quoteChar) inQuote = false;
                continue;
            }
            if (ch == '"' || ch == '\'') {
                inQuote = true;
                quoteChar = ch;
            } else if (ch == '[') {
                bracketDepth++;
            } else if (ch == ']' && bracketDepth > 0) {
                bracketDepth--;
            } else if (ch == '>' && bracketDepth == 0) {
                return i + 1;
            }
        }
        return len;
    }

    private static int findTagClose(@NonNull String xml, int start) {
        boolean inQuote = false;
        char quoteChar = 0;
        int len = xml.length();
        for (int i = start; i < len; i++) {
            char ch = xml.charAt(i);
            if (inQuote) {
                if (ch == quoteChar) inQuote = false;
            } else if (ch == '"' || ch == '\'') {
                inQuote = true;
                quoteChar = ch;
            } else if (ch == '>') {
                return i;
            }
        }
        return -1;
    }

    @NonNull
    private static String extractTagName(@NonNull String inner, boolean isClosing, boolean isSelfClosing) {
        int start = isClosing ? 1 : 0;
        int limit = isSelfClosing ? Math.max(start, inner.length() - 1) : inner.length();
        int end = start;
        while (end < limit && !Character.isWhitespace(inner.charAt(end))) {
            end++;
        }
        return inner.substring(start, end);
    }

    @NonNull
    private static String decodeStandardXmlEntities(@NonNull String input) {
        if (input.indexOf('&') < 0) {
            return input;
        }
        StringBuilder sb = new StringBuilder(input.length());
        int i = 0;
        int len = input.length();
        while (i < len) {
            char ch = input.charAt(i);
            if (ch == '&') {
                int semi = input.indexOf(';', i + 1);
                if (semi > i + 1 && semi - i <= 12) {
                    String entity = input.substring(i + 1, semi);
                    String decoded = decodeSingleXmlEntity(entity);
                    if (decoded != null) {
                        sb.append(decoded);
                        i = semi + 1;
                        continue;
                    }
                }
            }
            sb.append(ch);
            i++;
        }
        return sb.toString();
    }

    @Nullable
    private static String decodeSingleXmlEntity(@NonNull String entity) {
        switch (entity) {
            case "amp": return "&";
            case "lt": return "<";
            case "gt": return ">";
            case "quot": return "\"";
            case "apos": return "'";
            default:
                if (entity.startsWith("#x") || entity.startsWith("#X")) {
                    try {
                        int cp = Integer.parseInt(entity.substring(2), 16);
                        if (cp > 0 && Character.isValidCodePoint(cp)) {
                            return new String(Character.toChars(cp));
                        }
                    } catch (NumberFormatException ignored) {
                        return null;
                    }
                } else if (entity.startsWith("#")) {
                    try {
                        int cp = Integer.parseInt(entity.substring(1), 10);
                        if (cp > 0 && Character.isValidCodePoint(cp)) {
                            return new String(Character.toChars(cp));
                        }
                    } catch (NumberFormatException ignored) {
                        return null;
                    }
                }
                return null;
        }
    }

    @NonNull
    private static String extractPdfText(@NonNull byte[] pdfBytes)
            throws UnsafeArchiveException {
        String rawLatin = new String(pdfBytes, StandardCharsets.ISO_8859_1);
        if (hasPdfEncryptDictionary(rawLatin)) {
            throw new UnsafeArchiveException("ENCRYPTED_PDF");
        }

        StringBuilder collected = new StringBuilder();
        int streamCount = 0;
        int totalInflated = 0;
        int searchFrom = 0;
        int len = rawLatin.length();

        while (searchFrom < len) {
            int streamKw = findKeyword(rawLatin, "stream", searchFrom);
            if (streamKw < 0) {
                break;
            }
            int dataStart = streamKw + 6;
            if (dataStart < len && rawLatin.charAt(dataStart) == '\r') {
                dataStart++;
            }
            if (dataStart < len && rawLatin.charAt(dataStart) == '\n') {
                dataStart++;
            } else if (streamKw + 6 >= len || rawLatin.charAt(streamKw + 6) != '\r') {
                searchFrom = streamKw + 6;
                continue;
            }

            int endStreamKw = rawLatin.indexOf("endstream", dataStart);
            if (endStreamKw < 0) {
                break;
            }
            streamCount++;
            if (streamCount > MAX_PDF_STREAMS) {
                break;
            }

            int dataEnd = endStreamKw;
            if (dataEnd > dataStart && rawLatin.charAt(dataEnd - 1) == '\n') {
                dataEnd--;
            }
            if (dataEnd > dataStart && rawLatin.charAt(dataEnd - 1) == '\r') {
                dataEnd--;
            }

            String dictWindow = rawLatin.substring(Math.max(0, streamKw - 320), streamKw);
            boolean flate = dictWindow.contains("/FlateDecode");
            byte[] streamPayload;
            if (flate) {
                streamPayload = inflateBounded(
                        pdfBytes,
                        dataStart,
                        Math.max(0, dataEnd - dataStart),
                        MAX_INFLATED_BYTES_PER_ENTRY,
                        MAX_TOTAL_UNCOMPRESSED_BYTES - totalInflated);
                if (streamPayload != null) {
                    totalInflated += streamPayload.length;
                }
            } else {
                int span = Math.max(0, dataEnd - dataStart);
                if (span > MAX_INFLATED_BYTES_PER_ENTRY
                        || span > MAX_TOTAL_UNCOMPRESSED_BYTES - totalInflated) {
                    throw new UnsafeArchiveException("PDF stream exceeds safety limit.");
                }
                streamPayload = new byte[span];
                System.arraycopy(pdfBytes, dataStart, streamPayload, 0, span);
                totalInflated += span;
            }

            if (streamPayload != null && streamPayload.length > 0) {
                String contentText = parsePdfContentOperators(
                        new String(streamPayload, StandardCharsets.ISO_8859_1));
                if (!contentText.isEmpty()) {
                    if (collected.length() > 0) {
                        collected.append('\n');
                    }
                    collected.append(contentText);
                }
            }
            searchFrom = endStreamKw + 9;
        }

        // Also check uncompressed top-level BT..ET blocks outside streams if streams yielded nothing
        if (collected.length() == 0 && rawLatin.contains("BT")) {
            collected.append(parsePdfContentOperators(rawLatin));
        }

        return collected.toString();
    }

    private static boolean hasPdfEncryptDictionary(@NonNull String rawLatin) {
        // Scan trailer and object headers outside stream..endstream payloads
        int pos = 0;
        int len = rawLatin.length();
        while (pos < len) {
            int streamPos = findKeyword(rawLatin, "stream", pos);
            int sliceEnd = streamPos >= 0 ? streamPos : len;
            String outside = rawLatin.substring(pos, sliceEnd);
            if (PDF_ENCRYPT_PATTERN.matcher(outside).find()) {
                return true;
            }
            if (streamPos < 0) break;
            int endStream = rawLatin.indexOf("endstream", streamPos + 6);
            if (endStream < 0) break;
            pos = endStream + 9;
        }
        return false;
    }

    private static int findKeyword(@NonNull String src, @NonNull String kw, int fromIndex) {
        int len = src.length();
        int idx = fromIndex;
        while (idx < len) {
            int hit = src.indexOf(kw, idx);
            if (hit < 0) return -1;
            boolean leftOk = hit == 0 || isPdfDelimiter(src.charAt(hit - 1));
            int after = hit + kw.length();
            boolean rightOk = after >= len || isPdfDelimiter(src.charAt(after));
            if (leftOk && rightOk) {
                return hit;
            }
            idx = hit + 1;
        }
        return -1;
    }

    private static boolean isPdfDelimiter(char ch) {
        return Character.isWhitespace(ch) || ch == '<' || ch == '>' || ch == '['
                || ch == ']' || ch == '(' || ch == ')' || ch == '/';
    }

    @Nullable
    private static byte[] inflateBounded(
            @NonNull byte[] src,
            int offset,
            int length,
            int maxEntryBytes,
            int remainingBudget
    ) throws UnsafeArchiveException {
        if (length <= 0 || offset < 0 || offset + length > src.length) {
            return new byte[0];
        }
        Inflater inflater = new Inflater();
        inflater.setInput(src, offset, length);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int written = 0;
        try {
            while (!inflater.finished()) {
                int count = inflater.inflate(buf);
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        break;
                    }
                } else {
                    written += count;
                    if (written > maxEntryBytes || written > remainingBudget) {
                        throw new UnsafeArchiveException("Inflated PDF stream exceeds safety limits.");
                    }
                    out.write(buf, 0, count);
                }
            }
            return out.toByteArray();
        } catch (DataFormatException e) {
            return null;
        } finally {
            inflater.end();
        }
    }

    @NonNull
    private static String parsePdfContentOperators(@NonNull String content) {
        StringBuilder out = new StringBuilder();
        boolean inText = false;
        String lastLiteral = null;
        StringBuilder lastArrayText = new StringBuilder();
        boolean hasArray = false;

        int i = 0;
        int len = content.length();
        while (i < len) {
            char c = content.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '%') {
                int nl = content.indexOf('\n', i);
                i = nl >= 0 ? nl + 1 : len;
                continue;
            }
            if (c == '(') {
                int[] nextPos = new int[1];
                String str = readPdfLiteralString(content, i, nextPos);
                if (inText) {
                    lastLiteral = str;
                    hasArray = false;
                }
                i = nextPos[0];
                continue;
            }
            if (c == '<') {
                if (i + 1 < len && content.charAt(i + 1) == '<') {
                    i += 2;
                    continue;
                }
                int close = content.indexOf('>', i + 1);
                if (close < 0) break;
                if (inText) {
                    lastLiteral = decodePdfHexString(content.substring(i + 1, close));
                    hasArray = false;
                }
                i = close + 1;
                continue;
            }
            if (c == '[') {
                int[] nextPos = new int[1];
                String arrText = readPdfArrayText(content, i, nextPos);
                if (inText) {
                    lastArrayText.setLength(0);
                    lastArrayText.append(arrText);
                    hasArray = true;
                    lastLiteral = null;
                }
                i = nextPos[0];
                continue;
            }
            if (c == '>' && i + 1 < len && content.charAt(i + 1) == '>') {
                i += 2;
                continue;
            }
            if (c == '/' || c == ']' || c == ')') {
                i++;
                while (i < len && !isPdfDelimiter(content.charAt(i))) i++;
                continue;
            }

            // Read operator / number token
            int start = i;
            while (i < len && !isPdfDelimiter(content.charAt(i))) {
                i++;
            }
            String token = content.substring(start, i);
            switch (token) {
                case "BT":
                    inText = true;
                    lastLiteral = null;
                    hasArray = false;
                    break;
                case "ET":
                    if (inText && out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                        out.append('\n');
                    }
                    inText = false;
                    lastLiteral = null;
                    hasArray = false;
                    break;
                case "Tj":
                    if (inText && lastLiteral != null) {
                        out.append(lastLiteral);
                        lastLiteral = null;
                    }
                    break;
                case "TJ":
                    if (inText && hasArray) {
                        out.append(lastArrayText);
                        lastArrayText.setLength(0);
                        hasArray = false;
                    } else if (inText && lastLiteral != null) {
                        out.append(lastLiteral);
                        lastLiteral = null;
                    }
                    break;
                case "'":
                case "\"":
                    if (inText && lastLiteral != null) {
                        if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                            out.append('\n');
                        }
                        out.append(lastLiteral);
                        lastLiteral = null;
                    }
                    break;
                case "T*":
                case "Td":
                case "TD":
                    if (inText && out.length() > 0) {
                        char prev = out.charAt(out.length() - 1);
                        if (prev != '\n' && prev != ' ') {
                            out.append('\n');
                        }
                    }
                    break;
                case "Tm":
                    if (inText && out.length() > 0) {
                        char prev = out.charAt(out.length() - 1);
                        if (prev != '\n' && prev != ' ') {
                            out.append(' ');
                        }
                    }
                    break;
                default:
                    break;
            }
        }
        return out.toString();
    }

    @NonNull
    private static String readPdfArrayText(
            @NonNull String content,
            int openBracketIdx,
            @NonNull int[] outNextPos
    ) {
        StringBuilder sb = new StringBuilder();
        int i = openBracketIdx + 1;
        int len = content.length();
        while (i < len) {
            char c = content.charAt(i);
            if (c == ']') {
                outNextPos[0] = i + 1;
                return sb.toString();
            }
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '(') {
                int[] nextPos = new int[1];
                sb.append(readPdfLiteralString(content, i, nextPos));
                i = nextPos[0];
                continue;
            }
            if (c == '<') {
                int close = content.indexOf('>', i + 1);
                if (close < 0) break;
                sb.append(decodePdfHexString(content.substring(i + 1, close)));
                i = close + 1;
                continue;
            }
            // Numeric kerning adjustment like -250: large negative gaps signify word space
            int start = i;
            while (i < len && !Character.isWhitespace(content.charAt(i))
                    && content.charAt(i) != ']' && content.charAt(i) != '(' && content.charAt(i) != '<') {
                i++;
            }
            String numToken = content.substring(start, i);
            try {
                double kern = Double.parseDouble(numToken);
                if (kern <= -120.0 && sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') {
                    sb.append(' ');
                }
            } catch (NumberFormatException ignored) {
                // Ignore non-numeric element
            }
        }
        outNextPos[0] = len;
        return sb.toString();
    }

    @NonNull
    private static String readPdfLiteralString(
            @NonNull String content,
            int openParenIdx,
            @NonNull int[] outNextPos
    ) {
        StringBuilder sb = new StringBuilder();
        int depth = 1;
        int i = openParenIdx + 1;
        int len = content.length();
        while (i < len && depth > 0) {
            char c = content.charAt(i++);
            if (c == '\\' && i < len) {
                char esc = content.charAt(i++);
                switch (esc) {
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case '(': sb.append('('); break;
                    case ')': sb.append(')'); break;
                    case '\\': sb.append('\\'); break;
                    case '\r':
                        if (i < len && content.charAt(i) == '\n') i++;
                        break;
                    case '\n':
                        break;
                    default:
                        if (esc >= '0' && esc <= '7') {
                            int oct = esc - '0';
                            for (int d = 0; d < 2 && i < len; d++) {
                                char oc = content.charAt(i);
                                if (oc >= '0' && oc <= '7') {
                                    oct = (oct * 8) + (oc - '0');
                                    i++;
                                } else {
                                    break;
                                }
                            }
                            sb.append((char) (oct & 0xFF));
                        } else {
                            sb.append(esc);
                        }
                        break;
                }
            } else if (c == '(') {
                depth++;
                sb.append(c);
            } else if (c == ')') {
                depth--;
                if (depth > 0) {
                    sb.append(c);
                }
            } else {
                sb.append(c);
            }
        }
        outNextPos[0] = i;
        return sb.toString();
    }

    @NonNull
    private static String decodePdfHexString(@NonNull String hexRaw) {
        StringBuilder clean = new StringBuilder(hexRaw.length());
        for (int i = 0; i < hexRaw.length(); i++) {
            char c = hexRaw.charAt(i);
            if (!Character.isWhitespace(c)) {
                clean.append(c);
            }
        }
        if (clean.length() == 0) return "";
        if ((clean.length() % 2) != 0) clean.append('0');

        byte[] bytes = new byte[clean.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            int hi = Character.digit(clean.charAt(i * 2), 16);
            int lo = Character.digit(clean.charAt(i * 2 + 1), 16);
            if (hi < 0 || lo < 0) return "";
            bytes[i] = (byte) ((hi << 4) | lo);
        }
        if (bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16BE);
        }
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }

    @NonNull
    private static String normalizeExtractedText(@Nullable String raw) {
        if (raw == null || raw.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(raw.length());
        int consecutiveNewlines = 0;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == '\r') {
                continue;
            }
            if (ch == '\n') {
                consecutiveNewlines++;
                if (consecutiveNewlines <= 2) {
                    sb.append('\n');
                }
                continue;
            }
            if (ch < 0x20 && ch != '\t') {
                continue;
            }
            consecutiveNewlines = 0;
            sb.append(ch);
        }
        return sb.toString().trim();
    }
}
