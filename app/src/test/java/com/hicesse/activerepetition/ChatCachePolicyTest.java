package com.hicesse.activerepetition;

import com.hicesse.activerepetition.ai.ChatCacheCodec;
import com.hicesse.activerepetition.ai.ChatCacheStore;
import com.hicesse.activerepetition.ai.ChatMessage;
import com.hicesse.activerepetition.ai.ChatRetentionPolicy;
import com.hicesse.activerepetition.ai.DraftCard;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChatCachePolicyTest {

    private static final long DAY_MS = 24L * 60L * 60L * 1000L;

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void retentionNeverKeepsVeryOldMessages() {
        long nowMs = 1_800_000_000_000L;
        ChatMessage ancient = new ChatMessage("m1", ChatMessage.ROLE_USER, "Old note",
                nowMs - 400L * DAY_MS, Collections.emptyList());
        ChatMessage recent = new ChatMessage("m2", ChatMessage.ROLE_ASSISTANT, "Reply",
                nowMs - 1_000L, Collections.emptyList());

        List<ChatMessage> result = ChatRetentionPolicy.pruneExpired(
                Arrays.asList(ancient, recent),
                ChatRetentionPolicy.RETENTION_NEVER,
                nowMs
        );
        assertEquals(2, result.size());
        assertEquals("m1", result.get(0).getId());
    }

    @Test
    public void retentionDaysPrunesExpiredMessagesOnly() {
        long nowMs = 1_800_000_000_000L;
        ChatMessage day8Old = new ChatMessage("old", ChatMessage.ROLE_USER, "8 days ago",
                nowMs - (8L * DAY_MS), Collections.emptyList());
        ChatMessage day7Exact = new ChatMessage("edge", ChatMessage.ROLE_USER, "Exactly 7 days",
                nowMs - (7L * DAY_MS), Collections.emptyList());
        ChatMessage day2Old = new ChatMessage("fresh", ChatMessage.ROLE_ASSISTANT, "2 days ago",
                nowMs - (2L * DAY_MS), Collections.emptyList());

        List<ChatMessage> kept7 = ChatRetentionPolicy.pruneExpired(
                Arrays.asList(day8Old, day7Exact, day2Old),
                ChatRetentionPolicy.RETENTION_7_DAYS,
                nowMs
        );
        assertEquals(2, kept7.size());
        assertEquals("edge", kept7.get(0).getId());
        assertEquals("fresh", kept7.get(1).getId());

        List<ChatMessage> kept14 = ChatRetentionPolicy.pruneExpired(
                Arrays.asList(day8Old, day7Exact, day2Old),
                ChatRetentionPolicy.RETENTION_14_DAYS,
                nowMs
        );
        assertEquals(3, kept14.size());
    }

    @Test
    public void pruneCapsMessageCountAtMaxCachedMessages() {
        long nowMs = 1_800_000_000_000L;
        List<ChatMessage> many = new ArrayList<>();
        for (int i = 0; i < 230; i++) {
            many.add(new ChatMessage("m" + i, ChatMessage.ROLE_USER, "Msg " + i,
                    nowMs - (230 - i) * 1000L, Collections.emptyList()));
        }

        List<ChatMessage> capped = ChatRetentionPolicy.pruneExpired(
                many, ChatRetentionPolicy.RETENTION_NEVER, nowMs);
        assertEquals(ChatRetentionPolicy.MAX_CACHED_MESSAGES, capped.size());
        assertEquals("m30", capped.get(0).getId());
        assertEquals("m229", capped.get(capped.size() - 1).getId());
    }

    @Test
    public void invalidRetentionDaysNormalizesToNever() {
        assertEquals(ChatRetentionPolicy.RETENTION_NEVER, ChatRetentionPolicy.normalizeDays(-5));
        assertEquals(ChatRetentionPolicy.RETENTION_NEVER, ChatRetentionPolicy.normalizeDays(3));
        assertEquals(ChatRetentionPolicy.RETENTION_30_DAYS, ChatRetentionPolicy.normalizeDays(30));
        assertEquals(ChatRetentionPolicy.RETENTION_90_DAYS, ChatRetentionPolicy.normalizeDays(90));
    }

    @Test
    public void formatHelpersProduceExpectedLabels() {
        assertEquals("Never", ChatRetentionPolicy.formatShortLabel(0));
        assertEquals("7 days", ChatRetentionPolicy.formatShortLabel(7));
        assertEquals("14 days", ChatRetentionPolicy.formatShortLabel(14));
        assertEquals("30 days", ChatRetentionPolicy.formatShortLabel(30));
        assertEquals("90 days", ChatRetentionPolicy.formatShortLabel(90));

        assertEquals("0 B", ChatRetentionPolicy.formatByteSize(0));
        assertEquals("512 B", ChatRetentionPolicy.formatByteSize(512));
        assertEquals("1.5 KB", ChatRetentionPolicy.formatByteSize(1536));
        assertEquals("2.0 MB", ChatRetentionPolicy.formatByteSize(2L * 1024L * 1024L));
    }

    @Test
    public void codecRoundTripPreservesDraftCardsAndHandlesCorruptJson() {
        DraftCard card1 = new DraftCard(
                "Apa itu SM-2?",
                "Algoritma spaced repetition yang mengatur interval ulasan.",
                "Study Skills",
                false
        );
        DraftCard card2 = new DraftCard(
                "TCP 3-way handshake",
                "SYN -> SYN-ACK -> ACK",
                "Computer Networks",
                true
        );

        ChatMessage userMsg = new ChatMessage("u1", ChatMessage.ROLE_USER, "Buatkan 2 kartu",
                1000L, Collections.emptyList());
        ChatMessage aiMsg = new ChatMessage("a1", ChatMessage.ROLE_ASSISTANT, "Ini drafnya:",
                2000L, Arrays.asList(card1, card2));

        String encoded = ChatCacheCodec.encode(Arrays.asList(userMsg, aiMsg));
        List<ChatMessage> decoded = ChatCacheCodec.decode(encoded);

        assertEquals(2, decoded.size());
        assertTrue(decoded.get(0).isUser());
        assertFalse(decoded.get(1).isUser());
        assertEquals(2, decoded.get(1).getCards().size());
        assertEquals("Apa itu SM-2?", decoded.get(1).getCards().get(0).getTitle());
        assertFalse(decoded.get(1).getCards().get(0).isSaved());
        assertTrue(decoded.get(1).getCards().get(1).isSaved());

        // Corrupt JSON must not crash
        assertTrue(ChatCacheCodec.decode("{broken json").isEmpty());
        assertTrue(ChatCacheCodec.decode(null).isEmpty());
    }

    @Test
    public void fileStoreSavesPrunesStatsAndClearsCleanly() throws Exception {
        File cacheFile = new File(tempFolder.getRoot(), "card00_chat_testuid.json");
        long nowMs = 1_800_000_000_000L;

        ChatMessage expired = new ChatMessage("m1", ChatMessage.ROLE_USER, "Old",
                nowMs - (45L * DAY_MS), Collections.emptyList());
        ChatMessage valid = new ChatMessage("m2", ChatMessage.ROLE_ASSISTANT, "Recent",
                nowMs - (5L * DAY_MS), Collections.emptyList());

        ChatCacheStore.save(cacheFile, Arrays.asList(expired, valid));
        assertTrue(cacheFile.exists());
        assertTrue(cacheFile.length() > 0);

        // Under Never retention, both remain
        ChatCacheStore.CacheStats statsNever = ChatCacheStore.getStats(
                cacheFile, ChatRetentionPolicy.RETENTION_NEVER, nowMs);
        assertEquals(2, statsNever.getMessageCount());
        assertTrue(statsNever.getSizeBytes() > 0);

        // Under 30-day retention, expired entry is pruned & persisted
        ChatCacheStore.CacheStats stats30 = ChatCacheStore.getStats(
                cacheFile, ChatRetentionPolicy.RETENTION_30_DAYS, nowMs);
        assertEquals(1, stats30.getMessageCount());
        assertTrue(stats30.getSizeBytes() > 0);

        // Clearing removes file completely
        assertTrue(ChatCacheStore.clear(cacheFile));
        assertFalse(cacheFile.exists());
        ChatCacheStore.CacheStats statsAfterClear = ChatCacheStore.getStats(
                cacheFile, ChatRetentionPolicy.RETENTION_NEVER, nowMs);
        assertEquals(0, statsAfterClear.getMessageCount());
        assertEquals(0L, statsAfterClear.getSizeBytes());
    }
}
