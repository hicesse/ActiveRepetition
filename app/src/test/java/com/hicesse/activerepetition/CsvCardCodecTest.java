package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.CardDifficulty;
import com.hicesse.activerepetition.domain.CsvCardCodec;
import com.hicesse.activerepetition.model.StudyTask;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CsvCardCodecTest {

    private static final String DEFAULT_NEXT_REVIEW = "2026-12-10";

    @Test
    public void rfc4180RoundTripHandlesCommasQuotesMultilineAndUtf8Bom() {
        StudyTask task = new StudyTask();
        task.setId("t1");
        task.setSubjectId("sub_algo");
        task.setTitle("What is \"Big-O\", precisely?");
        task.setNotes("Line 1: worst-case upper bound.\nLine 2: f(n) <= c * g(n), e.g. O(n log n)");
        task.setDifficulty(CardDifficulty.HARD);
        task.setStarred(true);
        task.setNextReview("2026-12-15");
        task.setEaseFactor(2.35);
        task.setIntervalDays(6);
        task.setRepetitions(2);
        task.setLastReviewedDate("2026-12-09");

        Map<String, String> subjectMap = new HashMap<>();
        subjectMap.put("sub_algo", "Algorithms, Part I");

        String csv = CsvCardCodec.exportToCsv(Collections.singletonList(task), subjectMap);
        assertTrue(csv.contains("\r\n"));

        // Prefix UTF-8 BOM to simulate Excel CSV export
        String bomCsv = "\uFEFF" + csv;
        CsvCardCodec.ParseResult res =
                CsvCardCodec.parseCsv(bomCsv, null, DEFAULT_NEXT_REVIEW);

        assertFalse(res.hasFatalError());
        assertTrue(res.rowErrors.isEmpty());
        assertEquals(1, res.validCards.size());

        CsvCardCodec.ParsedCard card = res.validCards.get(0);
        assertEquals("Algorithms, Part I", card.subjectTitle);
        assertEquals("What is \"Big-O\", precisely?", card.title);
        assertEquals("Line 1: worst-case upper bound.\nLine 2: f(n) <= c * g(n), e.g. O(n log n)", card.notes);
        assertEquals(CardDifficulty.HARD, card.difficulty);
        assertTrue(card.starred);
        assertEquals("2026-12-15", card.nextReview);
        assertEquals(2.35, card.easeFactor, 0.001);
        assertEquals(6, card.intervalDays);
        assertEquals(2, card.repetitions);
        assertEquals("2026-12-09", card.lastReviewedDate);
    }

    @Test
    public void supportsMinimalTwoAndThreeColumnSpreadsheetsWithDefaults() {
        String twoCol = "title,notes\nWhat is TCP SYN?,Initiates 3-way handshake\n\"UDP, stateless\",\"Fast datagrams\"";
        CsvCardCodec.ParseResult twoColRes =
                CsvCardCodec.parseCsv(twoCol, "Computer Networks", DEFAULT_NEXT_REVIEW);

        assertFalse(twoColRes.hasFatalError());
        assertEquals(2, twoColRes.validCards.size());
        assertEquals("Computer Networks", twoColRes.validCards.get(0).subjectTitle);
        assertEquals("What is TCP SYN?", twoColRes.validCards.get(0).title);
        assertEquals(CardDifficulty.NORMAL, twoColRes.validCards.get(0).difficulty);
        assertFalse(twoColRes.validCards.get(0).starred);
        assertEquals(DEFAULT_NEXT_REVIEW, twoColRes.validCards.get(0).nextReview);
        assertEquals(2.5, twoColRes.validCards.get(0).easeFactor, 0.001);
        assertEquals(1, twoColRes.validCards.get(0).intervalDays);
        assertEquals(0, twoColRes.validCards.get(0).repetitions);
        assertNull(twoColRes.validCards.get(0).lastReviewedDate);

        String threeCol = "Subject,Front,Back\r\nBiology,Mitochondria,Powerhouse of the cell\r\nChemistry,Avogadro constant,6.022e23";
        CsvCardCodec.ParseResult threeColRes =
                CsvCardCodec.parseCsv(threeCol, null, DEFAULT_NEXT_REVIEW);
        assertFalse(threeColRes.hasFatalError());
        assertEquals(2, threeColRes.validCards.size());
        assertEquals(2, threeColRes.distinctSubjects.size());
        assertTrue(threeColRes.distinctSubjects.contains("Biology"));
        assertTrue(threeColRes.distinctSubjects.contains("Chemistry"));
    }

    @Test
    public void exportSanitizesSpreadsheetFormulaInjectionVectorsAndPreservesSafeText() {
        assertEquals("'=CMD|'/C calc'!A0", CsvCardCodec.sanitizeForSpreadsheetExport("=CMD|'/C calc'!A0"));
        assertEquals("'+1+1", CsvCardCodec.sanitizeForSpreadsheetExport("+1+1"));
        assertEquals("'-2+3", CsvCardCodec.sanitizeForSpreadsheetExport("-2+3"));
        assertEquals("'@SUM(A1)", CsvCardCodec.sanitizeForSpreadsheetExport("@SUM(A1)"));
        assertEquals("'\t=1+1", CsvCardCodec.sanitizeForSpreadsheetExport("\t=1+1"));
        assertEquals("'\n@A1", CsvCardCodec.sanitizeForSpreadsheetExport("\n@A1"));
        assertEquals("' =SUM(A1:A5)", CsvCardCodec.sanitizeForSpreadsheetExport(" =SUM(A1:A5)"));
        assertEquals("'  +cmd", CsvCardCodec.sanitizeForSpreadsheetExport("  +cmd"));
        assertEquals("'|calc", CsvCardCodec.sanitizeForSpreadsheetExport("|calc"));
        assertEquals("'\u000B-1+2", CsvCardCodec.sanitizeForSpreadsheetExport("\u000B-1+2"));
        assertEquals("'\tplain-tab-shift", CsvCardCodec.sanitizeForSpreadsheetExport("\tplain-tab-shift"));
        assertEquals("'\rplain-cr-shift", CsvCardCodec.sanitizeForSpreadsheetExport("\rplain-cr-shift"));

        // Safe academic strings must remain untouched
        assertEquals("What is O(n log n)?", CsvCardCodec.sanitizeForSpreadsheetExport("What is O(n log n)?"));
        assertEquals("C++ pointers", CsvCardCodec.sanitizeForSpreadsheetExport("C++ pointers"));
        assertEquals("e-mail protocols", CsvCardCodec.sanitizeForSpreadsheetExport("e-mail protocols"));
        assertEquals("", CsvCardCodec.sanitizeForSpreadsheetExport(""));
        assertNull(CsvCardCodec.sanitizeForSpreadsheetExport(null));

        StudyTask evilTask = new StudyTask();
        evilTask.setSubjectId("s1");
        evilTask.setTitle("=HYPERLINK(\"http://evil\",\"click\")");
        evilTask.setNotes("-1+1");
        evilTask.setNextReview("2026-12-10");
        evilTask.setEaseFactor(2.5);
        evilTask.setIntervalDays(1);

        Map<String, String> map = Collections.singletonMap("s1", "@BadSubject");
        String exported = CsvCardCodec.exportToCsv(Collections.singletonList(evilTask), map);
        assertTrue(exported.contains("'@BadSubject"));
        assertTrue(exported.contains("'=HYPERLINK("));
        assertTrue(exported.contains("'-1+1"));
    }

    @Test
    public void parseValidatesMalformedQuotesMissingFieldsDatesEaseAndSafetyLimits() {
        // 1. Unclosed quote -> fatal
        CsvCardCodec.ParseResult unclosed =
                CsvCardCodec.parseCsv("title,notes\n\"Unclosed quote,notes", "Sub", DEFAULT_NEXT_REVIEW);
        assertTrue(unclosed.hasFatalError());

        // 2. Binary NUL byte -> fatal
        byte[] binaryBytes = new byte[]{'t', 'i', 't', 'l', 'e', ',', 'n', 'o', 't', 'e', 's', '\n', 'a', 0, 'b'};
        CsvCardCodec.ParseResult binaryRes =
                CsvCardCodec.parseBytes(binaryBytes, "Sub", DEFAULT_NEXT_REVIEW);
        assertTrue(binaryRes.hasFatalError());

        // 3. File size > 1 MiB -> fatal
        byte[] oversized = new byte[CsvCardCodec.MAX_FILE_BYTES + 1];
        Arrays.fill(oversized, (byte) 'a');
        CsvCardCodec.ParseResult oversizedRes =
                CsvCardCodec.parseBytes(oversized, "Sub", DEFAULT_NEXT_REVIEW);
        assertTrue(oversizedRes.hasFatalError());

        // 4. > 1,000 data rows -> fatal
        StringBuilder tooMany = new StringBuilder("title,notes\n");
        for (int i = 0; i < CsvCardCodec.MAX_DATA_ROWS + 1; i++) {
            tooMany.append("Card ").append(i).append(",Note\n");
        }
        CsvCardCodec.ParseResult rowLimitRes =
                CsvCardCodec.parseCsv(tooMany.toString(), "Sub", DEFAULT_NEXT_REVIEW);
        assertTrue(rowLimitRes.hasFatalError());

        // 5. Missing title, missing subject (without fixed subject), bad date fallback, low ease clamp
        String mixed = "subject,title,notes,next_review,ease_factor,interval_days,repetitions\n"
                + ",Missing subject card,notes,2026-12-10,2.5,1,0\n"
                + "Physics,,Missing title card,2026-12-10,2.5,1,0\n"
                + "Physics,Ohm's Law,V = I * R,not-a-date,0.8,0,-2\n";
        CsvCardCodec.ParseResult mixedRes =
                CsvCardCodec.parseCsv(mixed, null, DEFAULT_NEXT_REVIEW);
        assertFalse(mixedRes.hasFatalError());
        assertEquals(1, mixedRes.validCards.size());
        assertEquals(2, mixedRes.rowErrors.size());
        assertEquals(2, mixedRes.rowErrors.get(0).lineNumber);
        assertEquals(3, mixedRes.rowErrors.get(1).lineNumber);
        assertFalse(mixedRes.warnings.isEmpty());

        CsvCardCodec.ParsedCard ok = mixedRes.validCards.get(0);
        assertEquals(DEFAULT_NEXT_REVIEW, ok.nextReview);
        assertEquals(1.3, ok.easeFactor, 0.001);
        assertEquals(1, ok.intervalDays);
        assertEquals(0, ok.repetitions);
    }

    @Test
    public void parseBytesRejectsMissingTitleHeaderAndComputesBatchRangesAndFilenames() {
        byte[] noTitleHeader = "foo,bar\n1,2\n".getBytes(StandardCharsets.UTF_8);
        CsvCardCodec.ParseResult missingCol =
                CsvCardCodec.parseBytes(noTitleHeader, "Sub", DEFAULT_NEXT_REVIEW);
        assertTrue(missingCol.hasFatalError());
        assertNotNull(missingCol.fatalError);

        List<int[]> ranges = CsvCardCodec.computeBatchRanges(1000, 450);
        assertEquals(3, ranges.size());
        assertEquals(0, ranges.get(0)[0]);
        assertEquals(450, ranges.get(0)[1]);
        assertEquals(450, ranges.get(1)[0]);
        assertEquals(900, ranges.get(1)[1]);
        assertEquals(900, ranges.get(2)[0]);
        assertEquals(1000, ranges.get(2)[1]);

        assertTrue(CsvCardCodec.computeBatchRanges(0, 450).isEmpty());

        assertEquals(
                "active-repetition-computer-networks-101-2026-12-09.csv",
                CsvCardCodec.buildExportFilename("Computer Networks 101", "2026-12-09")
        );
        assertEquals(
                "active-repetition-all-2026-12-09.csv",
                CsvCardCodec.buildExportFilename(null, "2026-12-09")
        );
    }
}
