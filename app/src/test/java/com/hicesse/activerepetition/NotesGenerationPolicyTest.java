package com.hicesse.activerepetition;

import com.hicesse.activerepetition.ai.ArchivistApiClient;
import com.hicesse.activerepetition.ai.DraftCard;
import com.hicesse.activerepetition.ai.EditableDraftCard;
import com.hicesse.activerepetition.ai.StudyContextSnapshot;
import com.hicesse.activerepetition.domain.NotesGenerationPolicy;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NotesGenerationPolicyTest {

    private static String repeatChar(char c, int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
        return sb.toString();
    }

    @Test
    public void validateNotesEnforcesMinimumAndMaximumBounds() {
        NotesGenerationPolicy.NotesValidationResult emptyRes =
                NotesGenerationPolicy.validateNotes("   ");
        assertFalse(emptyRes.isValid());
        assertEquals(NotesGenerationPolicy.ValidationStatus.TOO_SHORT, emptyRes.getStatus());

        NotesGenerationPolicy.NotesValidationResult sparseRes =
                NotesGenerationPolicy.validateNotes("a                              b");
        assertFalse(sparseRes.isValid());
        assertEquals(NotesGenerationPolicy.ValidationStatus.TOO_SHORT, sparseRes.getStatus());

        String twentyNine = repeatChar('x', 29);
        NotesGenerationPolicy.NotesValidationResult twentyNineRes =
                NotesGenerationPolicy.validateNotes(twentyNine);
        assertFalse(twentyNineRes.isValid());
        assertEquals(NotesGenerationPolicy.ValidationStatus.TOO_SHORT, twentyNineRes.getStatus());

        String thirty = repeatChar('x', 30);
        NotesGenerationPolicy.NotesValidationResult thirtyRes =
                NotesGenerationPolicy.validateNotes("  " + thirty + "  ");
        assertTrue(thirtyRes.isValid());
        assertEquals(NotesGenerationPolicy.ValidationStatus.VALID, thirtyRes.getStatus());
        assertEquals(30, thirtyRes.getCharCount());
        assertEquals(thirty, thirtyRes.getNormalizedNotes());

        String exactMax = repeatChar('k', NotesGenerationPolicy.MAX_NOTES_CHARS);
        NotesGenerationPolicy.NotesValidationResult maxRes =
                NotesGenerationPolicy.validateNotes(exactMax);
        assertTrue(maxRes.isValid());
        assertEquals(NotesGenerationPolicy.MAX_NOTES_CHARS, maxRes.getCharCount());

        String overMax = repeatChar('k', NotesGenerationPolicy.MAX_NOTES_CHARS + 1);
        NotesGenerationPolicy.NotesValidationResult overMaxRes =
                NotesGenerationPolicy.validateNotes(overMax);
        assertFalse(overMaxRes.isValid());
        assertEquals(NotesGenerationPolicy.ValidationStatus.TOO_LONG, overMaxRes.getStatus());
    }

    @Test
    public void clampCardCountEnforcesThreeToFifteenRange() {
        assertEquals(3, NotesGenerationPolicy.clampCardCount(-10));
        assertEquals(3, NotesGenerationPolicy.clampCardCount(0));
        assertEquals(3, NotesGenerationPolicy.clampCardCount(2));
        assertEquals(3, NotesGenerationPolicy.clampCardCount(3));
        assertEquals(8, NotesGenerationPolicy.clampCardCount(8));
        assertEquals(15, NotesGenerationPolicy.clampCardCount(15));
        assertEquals(15, NotesGenerationPolicy.clampCardCount(16));
        assertEquals(15, NotesGenerationPolicy.clampCardCount(99));
    }

    @Test
    public void filterSelectedValidExcludesUncheckedAndBlankTitleDrafts() {
        List<EditableDraftCard> drafts = Arrays.asList(
                new EditableDraftCard("TCP Three-Way Handshake", "SYN, SYN-ACK, ACK", "Networks", true),
                new EditableDraftCard("   ", "Blank title should be skipped", "Networks", true),
                new EditableDraftCard("UDP Statelessness", "No handshake", "Networks", false),
                new EditableDraftCard("  ARP Resolution  ", "Maps IPv4 to MAC", "Networks", true)
        );

        List<EditableDraftCard> valid = NotesGenerationPolicy.filterSelectedValid(drafts);
        assertEquals(2, valid.size());
        assertEquals("TCP Three-Way Handshake", valid.get(0).getTitle());
        assertEquals("  ARP Resolution  ", valid.get(1).getTitle());

        assertTrue(NotesGenerationPolicy.filterSelectedValid(Collections.emptyList()).isEmpty());
        assertTrue(NotesGenerationPolicy.filterSelectedValid(null).isEmpty());
    }

    @Test
    public void fromDraftCardsSelectsAllDraftsByDefault() {
        List<DraftCard> apiCards = Arrays.asList(
                new DraftCard("Prompt 1", "Answer 1", "Biology", false),
                new DraftCard("Prompt 2", "Answer 2", "Biology", false)
        );
        List<EditableDraftCard> editable = EditableDraftCard.fromDraftCards(apiCards);
        assertEquals(2, editable.size());
        assertTrue(editable.get(0).isSelected());
        assertTrue(editable.get(1).isSelected());
        assertEquals("Prompt 1", editable.get(0).getTitle());
    }

    @Test
    public void buildNotesRequestJsonSetsGenerateModeEmptyHistoryAndClampedCount() throws Exception {
        StudyContextSnapshot snapshot = new StudyContextSnapshot(
                "notes_to_cards",
                "sub_os",
                "Operating Systems",
                Collections.singletonList("Operating Systems"),
                2,
                0,
                12,
                4,
                Collections.emptyList()
        );

        String jsonStr = ArchivistApiClient.buildNotesRequestJson(
                "  Virtual memory uses page tables and TLB lookups.  ",
                25,
                "Operating Systems",
                snapshot
        );

        JSONObject root = new JSONObject(jsonStr);
        assertEquals("generate_notes", root.getString("mode"));
        assertEquals("Virtual memory uses page tables and TLB lookups.", root.getString("message"));
        assertEquals(15, root.getInt("targetCardCount"));
        assertEquals("Operating Systems", root.getString("targetSubject"));
        assertEquals(0, root.getJSONArray("history").length());
        assertEquals("Operating Systems", root.getJSONObject("context").getString("activeSubject"));
    }

    @Test
    public void parseSuccessResponseSupportsFifteenCardsForNotesMode() throws Exception {
        JSONArray cards = new JSONArray();
        for (int i = 1; i <= 15; i++) {
            JSONObject c = new JSONObject();
            c.put("title", "Concept #" + i);
            c.put("notes", "Concise active-recall answer #" + i);
            c.put("suggestedSubject", "Databases");
            cards.put(c);
        }
        JSONObject payload = new JSONObject();
        payload.put("reply", "Drafted 15 flashcards from your notes.");
        payload.put("cards", cards);

        ArchivistApiClient.ChatResponse resp =
                ArchivistApiClient.parseSuccessResponse(payload.toString());
        assertEquals(15, resp.getCards().size());
        assertEquals("Concept #1", resp.getCards().get(0).getTitle());
        assertEquals("Concept #15", resp.getCards().get(14).getTitle());
    }
}
