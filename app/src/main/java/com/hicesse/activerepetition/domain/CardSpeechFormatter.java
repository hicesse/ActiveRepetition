package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Pure-Java text cleaner preparing flashcard front/back text for on-device
 * {@code TextToSpeech} playback without reading URLs or raw Markdown syntax aloud.
 */
public final class CardSpeechFormatter {

    public static final int MAX_SPEECH_CHARS = 1200;

    private static final Pattern URL_PATTERN =
            Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);
    private static final Pattern MARKDOWN_HEADING_PATTERN =
            Pattern.compile("(?m)^\\s{0,3}#{1,6}\\s+");
    private static final Pattern MARKDOWN_BULLET_PATTERN =
            Pattern.compile("(?m)^\\s*[-*+]\\s+");
    private static final Pattern MARKDOWN_EMPHASIS_PATTERN =
            Pattern.compile("[`*_~]+");
    private static final Pattern NEWLINES_PATTERN =
            Pattern.compile("\\s*\\n+\\s*");
    private static final Pattern MULTISPACE_PATTERN =
            Pattern.compile("\\s{2,}");

    private CardSpeechFormatter() {}

    @NonNull
    public static String buildSpokenText(
            @Nullable String title,
            @Nullable String notes,
            boolean includeNotes
    ) {
        String cleanTitle = cleanSegment(title);
        if (!includeNotes) {
            return clamp(cleanTitle);
        }
        String cleanNotes = cleanSegment(notes);
        if (cleanNotes.isEmpty()) {
            return clamp(cleanTitle);
        }
        if (cleanTitle.isEmpty()) {
            return clamp(cleanNotes);
        }
        String separator = (cleanTitle.endsWith(".")
                || cleanTitle.endsWith("!")
                || cleanTitle.endsWith("?")) ? " " : ". ";
        return clamp(cleanTitle + separator + cleanNotes);
    }

    @NonNull
    private static String cleanSegment(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String text = raw.replace("\r\n", "\n").replace('\r', '\n');
        text = URL_PATTERN.matcher(text).replaceAll("");
        text = MARKDOWN_HEADING_PATTERN.matcher(text).replaceAll("");
        text = MARKDOWN_BULLET_PATTERN.matcher(text).replaceAll("");
        text = MARKDOWN_EMPHASIS_PATTERN.matcher(text).replaceAll("");
        text = NEWLINES_PATTERN.matcher(text).replaceAll(". ");
        text = MULTISPACE_PATTERN.matcher(text).replaceAll(" ").trim();
        while (text.startsWith(".")) {
            text = text.substring(1).trim();
        }
        return text;
    }

    @NonNull
    private static String clamp(@NonNull String text) {
        if (text.length() <= MAX_SPEECH_CHARS) {
            return text;
        }
        return text.substring(0, MAX_SPEECH_CHARS).trim();
    }
}
