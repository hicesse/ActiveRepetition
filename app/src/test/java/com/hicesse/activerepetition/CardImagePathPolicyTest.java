package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.CardImagePathPolicy;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CardImagePathPolicyTest {

    @Test
    public void buildSafeFileNameProducesIsolatedNameForValidIds() {
        assertEquals(
                "user_123__task-ABC_99.jpg",
                CardImagePathPolicy.buildSafeFileName("user_123", "task-ABC_99")
        );
    }

    @Test
    public void buildSafeFileNameRejectsTraversalSlashNullAndOversizedIds() {
        assertNull(CardImagePathPolicy.buildSafeFileName("../evil", "task1"));
        assertNull(CardImagePathPolicy.buildSafeFileName("user1", "a/b"));
        assertNull(CardImagePathPolicy.buildSafeFileName("user1", "a\\b"));
        assertNull(CardImagePathPolicy.buildSafeFileName("user1", ".."));
        assertNull(CardImagePathPolicy.buildSafeFileName(null, "task1"));
        assertNull(CardImagePathPolicy.buildSafeFileName("user1", "   "));

        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < 129; i++) tooLong.append('x');
        assertNull(CardImagePathPolicy.buildSafeFileName("user1", tooLong.toString()));
    }

    @Test
    public void matchesUserPrefixEnforcesPerUserIsolation() {
        assertTrue(CardImagePathPolicy.matchesUserPrefix("uidAlpha__card1.jpg", "uidAlpha"));
        assertFalse(CardImagePathPolicy.matchesUserPrefix("uidAlphaBeta__card1.jpg", "uidAlpha"));
        assertFalse(CardImagePathPolicy.matchesUserPrefix("uidAlpha__card1.png", "uidAlpha"));
        assertFalse(CardImagePathPolicy.matchesUserPrefix("uidAlpha__card1.jpg", "../uidAlpha"));
    }
}
