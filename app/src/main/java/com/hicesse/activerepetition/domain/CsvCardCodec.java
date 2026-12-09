package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.model.StudyTask;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure JVM RFC-4180 CSV encoder/decoder for flashcard backup & deck sharing (F5).
 * Includes spreadsheet formula-injection sanitization, resource limits, and batch chunk helpers.
 */
public final class CsvCardCodec {

    public static final int MAX_FILE_BYTES = 1024 * 1024; // 1 MiB
    public static final int MAX_DATA_ROWS = 1000;
    public static final int DEFAULT_BATCH_CHUNK_SIZE = 450;
    public static final int MAX_SUBJECT_CHARS = 60;
    public static final int MAX_TITLE_CHARS = 500;
    public static final int MAX_NOTES_CHARS = 5000;

    private static final String[] EXPORT_HEADERS = new String[]{
            "subject",
            "title",
            "notes",
            "difficulty",
            "starred",
            "next_review",
            "ease_factor",
            "interval_days",
            "repetitions",
            "last_reviewed_date"
    };

    private CsvCardCodec() {
    }

    public static final class ParsedCard {
        public final int lineNumber;
        @NonNull
        public final String subjectTitle;
        @NonNull
        public final String title;
        @Nullable
        public final String notes;
        @NonNull
        public final String difficulty;
        public final boolean starred;
        @NonNull
        public final String nextReview;
        public final double easeFactor;
        public final int intervalDays;
        public final int repetitions;
        @Nullable
        public final String lastReviewedDate;

        public ParsedCard(
                int lineNumber,
                @NonNull String subjectTitle,
                @NonNull String title,
                @Nullable String notes,
                @NonNull String difficulty,
                boolean starred,
                @NonNull String nextReview,
                double easeFactor,
                int intervalDays,
                int repetitions,
                @Nullable String lastReviewedDate
        ) {
            this.lineNumber = lineNumber;
            this.subjectTitle = subjectTitle;
            this.title = title;
            this.notes = notes;
            this.difficulty = difficulty;
            this.starred = starred;
            this.nextReview = nextReview;
            this.easeFactor = easeFactor;
            this.intervalDays = intervalDays;
            this.repetitions = repetitions;
            this.lastReviewedDate = lastReviewedDate;
        }
    }

    public static final class RowError {
        public final int lineNumber;
        @NonNull
        public final String reason;

        public RowError(int lineNumber, @NonNull String reason) {
            this.lineNumber = lineNumber;
            this.reason = reason;
        }
    }

    public static final class ParseResult {
        @NonNull
        public final List<ParsedCard> validCards;
        @NonNull
        public final List<RowError> rowErrors;
        @NonNull
        public final List<String> warnings;
        @Nullable
        public final String fatalError;
        @NonNull
        public final Set<String> distinctSubjects;

        public ParseResult(
                @NonNull List<ParsedCard> validCards,
                @NonNull List<RowError> rowErrors,
                @NonNull List<String> warnings,
                @Nullable String fatalError,
                @NonNull Set<String> distinctSubjects
        ) {
            this.validCards = Collections.unmodifiableList(validCards);
            this.rowErrors = Collections.unmodifiableList(rowErrors);
            this.warnings = Collections.unmodifiableList(warnings);
            this.fatalError = fatalError;
            this.distinctSubjects = Collections.unmodifiableSet(distinctSubjects);
        }

        public boolean hasFatalError() {
            return fatalError != null && !fatalError.isEmpty();
        }
    }

    /**
     * Neutralizes spreadsheet DDE / formula injection vectors (=, +, -, @, |, and leading
     * tab/CR or whitespace-prefixed formulas) by prefixing a leading apostrophe on export.
     */
    @Nullable
    public static String sanitizeForSpreadsheetExport(@Nullable String raw) {
        if (raw == null || raw.isEmpty()) {
            return raw;
        }
        char firstChar = raw.charAt(0);
        if (firstChar == '\t' || firstChar == '\r') {
            return "'" + raw;
        }
        int idx = 0;
        while (idx < raw.length()) {
            char c = raw.charAt(idx);
            if (c <= ' ' || Character.isWhitespace(c)) {
                idx++;
            } else {
                break;
            }
        }
        if (idx >= raw.length()) {
            return raw;
        }
        char firstNonWs = raw.charAt(idx);
        if (firstNonWs == '=' || firstNonWs == '+' || firstNonWs == '-'
                || firstNonWs == '@' || firstNonWs == '|') {
            return "'" + raw;
        }
        return raw;
    }

    @NonNull
    public static String exportToCsv(
            @NonNull List<StudyTask> tasks,
            @NonNull Map<String, String> subjectNamesById
    ) {
        StringBuilder sb = new StringBuilder(Math.max(256, tasks.size() * 96));
        appendCsvRow(sb, EXPORT_HEADERS);

        for (StudyTask task : tasks) {
            if (task == null) continue;
            String subjRaw = task.getSubjectId() != null ? subjectNamesById.get(task.getSubjectId()) : "";
            String subject = sanitizeForSpreadsheetExport(subjRaw != null ? subjRaw : "");
            String title = sanitizeForSpreadsheetExport(task.getTitle() != null ? task.getTitle() : "");
            String notes = sanitizeForSpreadsheetExport(task.getNotes() != null ? task.getNotes() : "");
            String difficulty = CardDifficulty.normalize(task.getDifficulty());
            String starred = task.isStarred() ? "true" : "false";
            String nextReview = task.getNextReview() != null ? task.getNextReview() : "";
            double ef = Math.max(Sm2Algorithm.MIN_EASE_FACTOR, task.getEaseFactor());
            String easeStr = String.format(Locale.US, "%.2f", ef);
            String intervalStr = String.valueOf(Math.max(1, task.getIntervalDays()));
            String repsStr = String.valueOf(Math.max(0, task.getRepetitions()));
            String lastRev = task.getLastReviewedDate() != null ? task.getLastReviewedDate() : "";

            appendCsvRow(sb, new String[]{
                    subject != null ? subject : "",
                    title != null ? title : "",
                    notes != null ? notes : "",
                    difficulty,
                    starred,
                    nextReview,
                    easeStr,
                    intervalStr,
                    repsStr,
                    lastRev
            });
        }
        return sb.toString();
    }

    @NonNull
    public static ParseResult parseBytes(
            @Nullable byte[] rawBytes,
            @Nullable String fixedSubjectTitle,
            @NonNull String defaultNextReviewDate
    ) {
        if (rawBytes == null || rawBytes.length == 0) {
            return fatalResult("CSV file is empty.");
        }
        if (rawBytes.length > MAX_FILE_BYTES) {
            return fatalResult("CSV file exceeds the 1 MiB safety limit.");
        }
        for (byte b : rawBytes) {
            if (b == 0) {
                return fatalResult("Invalid binary data detected inside file.");
            }
        }
        String text = new String(rawBytes, StandardCharsets.UTF_8);
        return parseCsv(text, fixedSubjectTitle, defaultNextReviewDate);
    }

    @NonNull
    public static ParseResult parseCsv(
            @Nullable String rawText,
            @Nullable String fixedSubjectTitle,
            @NonNull String defaultNextReviewDate
    ) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return fatalResult("CSV file is empty.");
        }
        String text = rawText;
        if (text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        if (text.trim().isEmpty()) {
            return fatalResult("CSV file contains no records.");
        }

        List<CsvRecord> records = new ArrayList<>();
        String parseError = tokenizeRfc4180(text, records);
        if (parseError != null) {
            return fatalResult(parseError);
        }
        if (records.isEmpty()) {
            return fatalResult("CSV file has no header row.");
        }

        CsvRecord headerRecord = records.get(0);
        Map<String, Integer> cols = mapHeaders(headerRecord.fields);
        Integer titleCol = cols.get("title");
        if (titleCol == null) {
            return fatalResult("CSV header is missing the required 'title' column.");
        }

        String trimmedFixedSubject = fixedSubjectTitle != null ? fixedSubjectTitle.trim() : "";
        boolean hasFixedSubject = !trimmedFixedSubject.isEmpty();
        Integer subjectCol = cols.get("subject");
        if (subjectCol == null && !hasFixedSubject) {
            return fatalResult("CSV header must include a 'subject' column for multi-subject import.");
        }

        int dataRowCount = records.size() - 1;
        if (dataRowCount <= 0) {
            return fatalResult("CSV file contains a header row but no cards.");
        }
        if (dataRowCount > MAX_DATA_ROWS) {
            return fatalResult("CSV file exceeds the maximum of " + MAX_DATA_ROWS + " cards per import.");
        }

        String safeDefaultNextReview = DateUtils.isValidDate(defaultNextReviewDate)
                ? defaultNextReviewDate
                : DateUtils.todayStr();

        List<ParsedCard> validCards = new ArrayList<>();
        List<RowError> rowErrors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<String> distinctSubjects = new LinkedHashSet<>();

        Integer notesCol = cols.get("notes");
        Integer diffCol = cols.get("difficulty");
        Integer starredCol = cols.get("starred");
        Integer nextReviewCol = cols.get("next_review");
        Integer easeCol = cols.get("ease_factor");
        Integer intervalCol = cols.get("interval_days");
        Integer repsCol = cols.get("repetitions");
        Integer lastRevCol = cols.get("last_reviewed_date");

        for (int i = 1; i < records.size(); i++) {
            CsvRecord rec = records.get(i);
            int line = rec.lineNumber;

            String titleRaw = getCell(rec.fields, titleCol).trim();
            if (titleRaw.isEmpty()) {
                rowErrors.add(new RowError(line, "Missing required title"));
                continue;
            }
            if (titleRaw.length() > MAX_TITLE_CHARS) {
                titleRaw = titleRaw.substring(0, MAX_TITLE_CHARS);
                warnings.add("Line " + line + ": title clipped to " + MAX_TITLE_CHARS + " chars.");
            }

            String subjectRaw = subjectCol != null ? getCell(rec.fields, subjectCol).trim() : "";
            String resolvedSubject = !subjectRaw.isEmpty() ? subjectRaw : trimmedFixedSubject;
            if (resolvedSubject.isEmpty()) {
                rowErrors.add(new RowError(line, "Missing subject name"));
                continue;
            }
            if (resolvedSubject.length() > MAX_SUBJECT_CHARS) {
                resolvedSubject = resolvedSubject.substring(0, MAX_SUBJECT_CHARS);
                warnings.add("Line " + line + ": subject name clipped to " + MAX_SUBJECT_CHARS + " chars.");
            }

            String notesRaw = notesCol != null ? getCell(rec.fields, notesCol).trim() : "";
            if (notesRaw.length() > MAX_NOTES_CHARS) {
                notesRaw = notesRaw.substring(0, MAX_NOTES_CHARS);
                warnings.add("Line " + line + ": notes clipped to " + MAX_NOTES_CHARS + " chars.");
            }
            String resolvedNotes = notesRaw.isEmpty() ? null : notesRaw;

            String diffCell = diffCol != null ? getCell(rec.fields, diffCol).trim() : "";
            String difficulty = CardDifficulty.normalize(diffCell);
            boolean starred = starredCol != null && parseBooleanCell(getCell(rec.fields, starredCol));

            String nextReviewCell = nextReviewCol != null ? getCell(rec.fields, nextReviewCol).trim() : "";
            String nextReview;
            if (nextReviewCell.isEmpty()) {
                nextReview = safeDefaultNextReview;
            } else if (DateUtils.isValidDate(nextReviewCell)) {
                nextReview = nextReviewCell;
            } else {
                nextReview = safeDefaultNextReview;
                warnings.add("Line " + line + ": invalid next_review '" + nextReviewCell + "', defaulted.");
            }

            double defaultEase = CardDifficulty.initialEaseFactor(difficulty);
            double easeFactor = defaultEase;
            String easeCell = easeCol != null ? getCell(rec.fields, easeCol).trim() : "";
            if (!easeCell.isEmpty()) {
                try {
                    double parsedEase = Double.parseDouble(easeCell);
                    if (Double.isNaN(parsedEase) || Double.isInfinite(parsedEase)) {
                        warnings.add("Line " + line + ": invalid ease_factor, defaulted.");
                    } else if (parsedEase < Sm2Algorithm.MIN_EASE_FACTOR) {
                        easeFactor = Sm2Algorithm.MIN_EASE_FACTOR;
                        warnings.add("Line " + line + ": ease_factor clamped to 1.30.");
                    } else if (parsedEase > 10.0) {
                        easeFactor = 10.0;
                        warnings.add("Line " + line + ": ease_factor clamped to 10.0.");
                    } else {
                        easeFactor = parsedEase;
                    }
                } catch (NumberFormatException e) {
                    warnings.add("Line " + line + ": unparseable ease_factor '" + easeCell + "', defaulted.");
                }
            }

            int intervalDays = Sm2Algorithm.INITIAL_INTERVAL_DAYS;
            String intervalCell = intervalCol != null ? getCell(rec.fields, intervalCol).trim() : "";
            if (!intervalCell.isEmpty()) {
                try {
                    int parsedInt = Integer.parseInt(intervalCell);
                    if (parsedInt < 1) {
                        intervalDays = 1;
                        warnings.add("Line " + line + ": interval_days clamped to 1.");
                    } else {
                        intervalDays = parsedInt;
                    }
                } catch (NumberFormatException e) {
                    warnings.add("Line " + line + ": unparseable interval_days, defaulted to 1.");
                }
            }

            int repetitions = Sm2Algorithm.INITIAL_REPETITIONS;
            String repsCell = repsCol != null ? getCell(rec.fields, repsCol).trim() : "";
            if (!repsCell.isEmpty()) {
                try {
                    int parsedReps = Integer.parseInt(repsCell);
                    if (parsedReps < 0) {
                        repetitions = 0;
                        warnings.add("Line " + line + ": repetitions clamped to 0.");
                    } else {
                        repetitions = parsedReps;
                    }
                } catch (NumberFormatException e) {
                    warnings.add("Line " + line + ": unparseable repetitions, defaulted to 0.");
                }
            }

            String lastRevCell = lastRevCol != null ? getCell(rec.fields, lastRevCol).trim() : "";
            String lastReviewedDate = null;
            if (!lastRevCell.isEmpty()) {
                if (DateUtils.isValidDate(lastRevCell)) {
                    lastReviewedDate = lastRevCell;
                } else {
                    warnings.add("Line " + line + ": invalid last_reviewed_date ignored.");
                }
            }

            distinctSubjects.add(resolvedSubject);
            validCards.add(new ParsedCard(
                    line,
                    resolvedSubject,
                    titleRaw,
                    resolvedNotes,
                    difficulty,
                    starred,
                    nextReview,
                    easeFactor,
                    intervalDays,
                    repetitions,
                    lastReviewedDate
            ));
        }

        return new ParseResult(validCards, rowErrors, warnings, null, distinctSubjects);
    }

    /**
     * Splits {@code totalOps} into half-open ranges {@code [start, end)} no larger than
     * {@code maxBatchSize}.
     */
    @NonNull
    public static List<int[]> computeBatchRanges(int totalOps, int maxBatchSize) {
        List<int[]> ranges = new ArrayList<>();
        if (totalOps <= 0 || maxBatchSize <= 0) {
            return ranges;
        }
        for (int start = 0; start < totalOps; start += maxBatchSize) {
            int end = Math.min(start + maxBatchSize, totalOps);
            ranges.add(new int[]{start, end});
        }
        return ranges;
    }

    @NonNull
    public static String buildExportFilename(@Nullable String subjectTitle, @NonNull String dateStr) {
        String slug;
        if (subjectTitle == null || subjectTitle.trim().isEmpty()) {
            slug = "all";
        } else {
            slug = subjectTitle.trim()
                    .toLowerCase(Locale.US)
                    .replaceAll("[^a-z0-9]+", "-")
                    .replaceAll("^-+|-+$", "");
            if (slug.isEmpty()) {
                slug = "deck";
            } else if (slug.length() > 36) {
                slug = slug.substring(0, 36).replaceAll("-+$", "");
            }
        }
        String safeDate = DateUtils.isValidDate(dateStr) ? dateStr : "export";
        return "active-repetition-" + slug + "-" + safeDate + ".csv";
    }

    private static final class CsvRecord {
        final int lineNumber;
        final List<String> fields;

        CsvRecord(int lineNumber, List<String> fields) {
            this.lineNumber = lineNumber;
            this.fields = fields;
        }
    }

    @Nullable
    private static String tokenizeRfc4180(@NonNull String text, @NonNull List<CsvRecord> out) {
        int len = text.length();
        List<String> currentFields = new ArrayList<>();
        StringBuilder currentCell = new StringBuilder();
        boolean inQuotes = false;
        boolean fieldHasStarted = false;
        boolean justClosedQuote = false;
        int line = 1;
        int recordStartLine = 1;

        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < len && text.charAt(i + 1) == '"') {
                        currentCell.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                        justClosedQuote = true;
                    }
                } else {
                    if (c == '\r') {
                        line++;
                        if (i + 1 < len && text.charAt(i + 1) == '\n') {
                            currentCell.append("\r\n");
                            i++;
                        } else {
                            currentCell.append('\n');
                        }
                    } else if (c == '\n') {
                        line++;
                        currentCell.append('\n');
                    } else {
                        currentCell.append(c);
                    }
                }
            } else {
                if (c == '"' && !fieldHasStarted && currentCell.length() == 0) {
                    inQuotes = true;
                    fieldHasStarted = true;
                } else if (c == ',') {
                    currentFields.add(currentCell.toString());
                    currentCell.setLength(0);
                    fieldHasStarted = false;
                    justClosedQuote = false;
                } else if (c == '\r' || c == '\n') {
                    if (c == '\r' && i + 1 < len && text.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentFields.add(currentCell.toString());
                    if (!isBlankRow(currentFields)) {
                        out.add(new CsvRecord(recordStartLine, currentFields));
                    }
                    currentFields = new ArrayList<>();
                    currentCell.setLength(0);
                    fieldHasStarted = false;
                    justClosedQuote = false;
                    line++;
                    recordStartLine = line;
                } else {
                    if (justClosedQuote && !Character.isWhitespace(c)) {
                        return "Malformed quote near line " + line + ".";
                    }
                    if (!justClosedQuote) {
                        fieldHasStarted = true;
                        currentCell.append(c);
                    }
                }
            }
        }

        if (inQuotes) {
            return "Unclosed quote near line " + recordStartLine + ".";
        }

        if (fieldHasStarted || !currentFields.isEmpty()) {
            currentFields.add(currentCell.toString());
            if (!isBlankRow(currentFields)) {
                out.add(new CsvRecord(recordStartLine, currentFields));
            }
        }
        return null;
    }

    private static boolean isBlankRow(@NonNull List<String> fields) {
        if (fields.size() != 1) {
            return false;
        }
        return fields.get(0).trim().isEmpty();
    }

    @NonNull
    private static Map<String, Integer> mapHeaders(@NonNull List<String> headerFields) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < headerFields.size(); i++) {
            String key = headerFields.get(i).trim().toLowerCase(Locale.US);
            switch (key) {
                case "subject":
                case "deck":
                case "subject_title":
                    map.putIfAbsent("subject", i);
                    break;
                case "title":
                case "front":
                case "question":
                case "prompt":
                    map.putIfAbsent("title", i);
                    break;
                case "notes":
                case "back":
                case "answer":
                    map.putIfAbsent("notes", i);
                    break;
                case "difficulty":
                    map.putIfAbsent("difficulty", i);
                    break;
                case "starred":
                case "star":
                    map.putIfAbsent("starred", i);
                    break;
                case "next_review":
                case "nextreview":
                case "due":
                case "due_date":
                    map.putIfAbsent("next_review", i);
                    break;
                case "ease_factor":
                case "easefactor":
                case "ef":
                    map.putIfAbsent("ease_factor", i);
                    break;
                case "interval_days":
                case "intervaldays":
                case "interval":
                    map.putIfAbsent("interval_days", i);
                    break;
                case "repetitions":
                case "reps":
                    map.putIfAbsent("repetitions", i);
                    break;
                case "last_reviewed_date":
                case "lastrevieweddate":
                    map.putIfAbsent("last_reviewed_date", i);
                    break;
                default:
                    break;
            }
        }
        return map;
    }

    @NonNull
    private static String getCell(@NonNull List<String> row, int colIndex) {
        if (colIndex < 0 || colIndex >= row.size()) {
            return "";
        }
        String val = row.get(colIndex);
        return val != null ? val : "";
    }

    private static boolean parseBooleanCell(@NonNull String raw) {
        String lower = raw.trim().toLowerCase(Locale.US);
        return "true".equals(lower) || "1".equals(lower) || "yes".equals(lower);
    }

    @NonNull
    private static ParseResult fatalResult(@NonNull String message) {
        return new ParseResult(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                message,
                Collections.emptySet()
        );
    }

    private static void appendCsvRow(@NonNull StringBuilder sb, @NonNull String[] values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) sb.append(',');
            appendCsvField(sb, values[i]);
        }
        sb.append("\r\n");
    }

    private static void appendCsvField(@NonNull StringBuilder sb, @NonNull String raw) {
        boolean needsQuotes = raw.indexOf(',') >= 0
                || raw.indexOf('"') >= 0
                || raw.indexOf('\n') >= 0
                || raw.indexOf('\r') >= 0;
        if (!needsQuotes) {
            sb.append(raw);
            return;
        }
        sb.append('"');
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '"') {
                sb.append("\"\"");
            } else {
                sb.append(c);
            }
        }
        sb.append('"');
    }
}
