package com.hicesse.activerepetition;

import com.hicesse.activerepetition.ai.ArchivistBubbleCatalog;
import com.hicesse.activerepetition.ai.ArchivistBubbleEvent;
import com.hicesse.activerepetition.ai.ArchivistBubbleMessage;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ArchivistBubbleCatalogTest {

    @Test
    public void zeroOrNullOverdueReturnsNullMessage() {
        ArchivistBubbleCatalog catalog = new ArchivistBubbleCatalog(new Random(42));
        assertNull(catalog.buildMessage(ArchivistBubbleEvent.OVERDUE_ON_LAUNCH, null));
        assertNull(catalog.buildMessage(
                ArchivistBubbleEvent.OVERDUE_ON_LAUNCH,
                ArchivistBubbleCatalog.Payload.forOverdue(0)
        ));
    }

    @Test
    public void overdueMessageUsesSingularAndPluralAndDefaultDuration() {
        ArchivistBubbleCatalog catalog = new ArchivistBubbleCatalog(new Random(7));

        ArchivistBubbleMessage one = catalog.buildMessage(
                ArchivistBubbleEvent.OVERDUE_ON_LAUNCH,
                ArchivistBubbleCatalog.Payload.forOverdue(1)
        );
        assertNotNull(one);
        assertEquals(ArchivistBubbleEvent.OVERDUE_ON_LAUNCH, one.getEvent());
        assertEquals(4_470L, one.getHoldDurationMs());
        assertEquals(ArchivistBubbleMessage.TapAction.POP_DISMISS, one.getTapAction());
        assertTrue(one.getText().contains("1 "));
        assertFalse(one.getText().contains("cards"));

        ArchivistBubbleMessage many = catalog.buildMessage(
                ArchivistBubbleEvent.OVERDUE_ON_LAUNCH,
                ArchivistBubbleCatalog.Payload.forOverdue(4)
        );
        assertNotNull(many);
        assertTrue(many.getText().contains("4 "));
        assertTrue(many.getText().contains("cards"));
    }

    @Test
    public void nonRepeatingSelectionNeverRepeatsBackToBackAndCoversAllFiveVariants() {
        ArchivistBubbleCatalog catalog = new ArchivistBubbleCatalog(new Random(12345));
        assertEquals(5, catalog.getVariantCount(ArchivistBubbleEvent.OVERDUE_ON_LAUNCH));

        Set<String> seen = new HashSet<>();
        String previous = null;
        for (int i = 0; i < 40; i++) {
            ArchivistBubbleMessage msg = catalog.buildMessage(
                    ArchivistBubbleEvent.OVERDUE_ON_LAUNCH,
                    ArchivistBubbleCatalog.Payload.forOverdue(3)
            );
            assertNotNull(msg);
            if (previous != null) {
                assertNotEquals("Consecutive variants should not repeat", previous, msg.getText());
            }
            seen.add(msg.getText());
            previous = msg.getText();
        }
        assertEquals(5, seen.size());
    }
}
