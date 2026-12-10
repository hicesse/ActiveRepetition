package com.hicesse.activerepetition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.hicesse.activerepetition.ui.auth.AccountDeletionGuard;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AccountDeletionGuardTest {

    @Test
    public void isSameAccountEmail_matchesCaseInsensitiveAndTrimmedGmail() {
        assertTrue(AccountDeletionGuard.isSameAccountEmail("user@gmail.com", "user@gmail.com"));
        assertTrue(AccountDeletionGuard.isSameAccountEmail("User@Gmail.com", "  USER@GMAIL.COM  "));
        assertTrue(AccountDeletionGuard.isSameAccountEmail("user+tag@gmail.com", "USER+TAG@gmail.com"));
        assertTrue(AccountDeletionGuard.isSameAccountEmail("student@kampus.ac.id", "STUDENT@KAMPUS.AC.ID"));
        assertTrue(AccountDeletionGuard.isSameAccountEmail("user@googlemail.com", "user@googlemail.com"));
    }

    @Test
    public void isSameAccountEmail_rejectsDifferentOrInvalidAccounts() {
        assertFalse(AccountDeletionGuard.isSameAccountEmail("a@gmail.com", "b@gmail.com"));
        assertFalse(AccountDeletionGuard.isSameAccountEmail("user@gmail.com", "user@googlemail.com"));
        assertFalse(AccountDeletionGuard.isSameAccountEmail("user@mailinator.com", "user@mailinator.com"));
        assertFalse(AccountDeletionGuard.isSameAccountEmail("user@sub.yopmail.com", "user@sub.yopmail.com"));
        assertFalse(AccountDeletionGuard.isSameAccountEmail(null, "user@gmail.com"));
        assertFalse(AccountDeletionGuard.isSameAccountEmail("user@gmail.com", null));
        assertFalse(AccountDeletionGuard.isSameAccountEmail("", ""));
    }

    @Test
    public void isSameUid_validatesExactNonEmptyMatch() {
        assertTrue(AccountDeletionGuard.isSameUid("uid-123", "uid-123"));
        assertFalse(AccountDeletionGuard.isSameUid("uid-123", "uid-456"));
        assertFalse(AccountDeletionGuard.isSameUid("uid-123", "UID-123"));
        assertFalse(AccountDeletionGuard.isSameUid("", ""));
        assertFalse(AccountDeletionGuard.isSameUid(null, "uid-123"));
        assertFalse(AccountDeletionGuard.isSameUid("uid-123", null));
    }

    @Test
    public void chunkForBatchDelete_handlesBoundariesAndPreservesOrder() {
        assertTrue(AccountDeletionGuard.chunkForBatchDelete(
                Collections.emptyList(), AccountDeletionGuard.MAX_DELETE_BATCH_SIZE).isEmpty());

        List<Integer> one = makeSequence(1);
        List<List<Integer>> oneChunk = AccountDeletionGuard.chunkForBatchDelete(one, 450);
        assertEquals(1, oneChunk.size());
        assertEquals(1, oneChunk.get(0).size());

        List<Integer> exact = makeSequence(450);
        List<List<Integer>> exactChunk = AccountDeletionGuard.chunkForBatchDelete(exact, 450);
        assertEquals(1, exactChunk.size());
        assertEquals(450, exactChunk.get(0).size());

        List<Integer> overByOne = makeSequence(451);
        List<List<Integer>> twoChunks = AccountDeletionGuard.chunkForBatchDelete(overByOne, 450);
        assertEquals(2, twoChunks.size());
        assertEquals(450, twoChunks.get(0).size());
        assertEquals(1, twoChunks.get(1).size());
        assertEquals(Integer.valueOf(450), twoChunks.get(1).get(0));

        List<Integer> large = makeSequence(1001);
        List<List<Integer>> threeChunks = AccountDeletionGuard.chunkForBatchDelete(large, 450);
        assertEquals(3, threeChunks.size());
        assertEquals(450, threeChunks.get(0).size());
        assertEquals(450, threeChunks.get(1).size());
        assertEquals(101, threeChunks.get(2).size());
        assertEquals(Integer.valueOf(0), threeChunks.get(0).get(0));
        assertEquals(Integer.valueOf(1000), threeChunks.get(2).get(100));
    }

    @Test(expected = IllegalArgumentException.class)
    public void chunkForBatchDelete_rejectsZeroChunkSize() {
        AccountDeletionGuard.chunkForBatchDelete(makeSequence(3), 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void chunkForBatchDelete_rejectsAbove500ChunkSize() {
        AccountDeletionGuard.chunkForBatchDelete(makeSequence(3), 501);
    }

    private static List<Integer> makeSequence(int count) {
        List<Integer> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(i);
        }
        return list;
    }
}
