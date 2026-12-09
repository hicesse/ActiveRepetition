package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.CardSpeechFormatter;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CardSpeechFormatterTest {

    @Test
    public void buildsFrontOnlySpeechAndCombinesRevealedNotes() {
        String title = "What is Spaced Repetition?";
        String notes = "Reviewing right before forgetting strengthens recall.";

        assertEquals(title, CardSpeechFormatter.buildSpokenText(title, notes, false));
        assertEquals(
                "What is Spaced Repetition? Reviewing right before forgetting strengthens recall.",
                CardSpeechFormatter.buildSpokenText(title, notes, true)
        );
    }

    @Test
    public void stripsMarkdownMarkersAndUrlsAndHandlesEmptyInputs() {
        String title = "## `TCP` Handshake";
        String notes = "- **SYN** -> SYN-ACK -> ACK\nSee https://example.com/tcp-diagram for details.";

        String spoken = CardSpeechFormatter.buildSpokenText(title, notes, true);
        assertFalse(spoken.contains("https://"));
        assertFalse(spoken.contains("##"));
        assertFalse(spoken.contains("**"));
        assertFalse(spoken.contains("`"));
        assertTrue(spoken.contains("TCP Handshake."));
        assertTrue(spoken.contains("SYN -> SYN-ACK -> ACK"));

        assertEquals("", CardSpeechFormatter.buildSpokenText(null, null, true));
        assertEquals("Only Notes", CardSpeechFormatter.buildSpokenText("", "Only Notes", true));
    }

    @Test
    public void clampsLongTextAtMaxSpeechChars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1500; i++) {
            sb.append('A');
        }
        String spoken = CardSpeechFormatter.buildSpokenText(sb.toString(), "extra", true);
        assertEquals(CardSpeechFormatter.MAX_SPEECH_CHARS, spoken.length());
    }
}
