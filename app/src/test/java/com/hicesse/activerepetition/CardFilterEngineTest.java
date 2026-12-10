package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.CardDifficulty;
import com.hicesse.activerepetition.domain.CardFilterEngine;
import com.hicesse.activerepetition.domain.CardFilterEngine.FilterMode;
import com.hicesse.activerepetition.model.StudyTask;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Unit tests for F2 card search, filter chips, filter counts, and StudyTask.copy().
 */
public class CardFilterEngineTest {

    private static final String TODAY = "2026-12-09";

    private static StudyTask makeTask(
            String id,
            String title,
            String notes,
            String nextReview,
            int repetitions,
            String lastReviewedDate,
            boolean starred
    ) {
        StudyTask t = new StudyTask();
        t.setId(id);
        t.setSubjectId("sub-1");
        t.setTitle(title);
        t.setNotes(notes);
        t.setNextReview(nextReview);
        t.setEaseFactor(2.5);
        t.setIntervalDays(repetitions > 0 ? 6 : 1);
        t.setRepetitions(repetitions);
        t.setLastReviewedDate(lastReviewedDate);
        t.setCreatedAt(1000L);
        t.setDifficulty(CardDifficulty.NORMAL);
        t.setStarred(starred);
        return t;
    }

    @Test
    public void nullAndEmptyListsReturnEmptyResults() {
        assertTrue(CardFilterEngine.filter(null, FilterMode.ALL, "", TODAY).isEmpty());
        assertTrue(CardFilterEngine.filter(Collections.emptyList(), FilterMode.DUE, "algo", TODAY).isEmpty());

        Map<FilterMode, Integer> counts = CardFilterEngine.countByFilter(null, TODAY);
        for (FilterMode mode : FilterMode.values()) {
            assertEquals(Integer.valueOf(0), counts.get(mode));
        }
    }

    @Test
    public void filterModesPartitionDueOverdueNewStarredAndAllAccurately() {
        StudyTask dueNew = makeTask("t1", "Binary Search", "O(log n)", TODAY, 0, null, true);
        StudyTask dueDoneToday = makeTask("t2", "Quick Sort", "Partition", TODAY, 1, TODAY, false);
        StudyTask overdue = makeTask("t3", "Dijkstra", null, "2026-12-05", 2, "2026-12-01", false);
        StudyTask futureNew = makeTask("t4", "Heapify", "Build max heap", "2026-12-12", 0, null, true);
        StudyTask resetAfterFail = makeTask("t5", "Red-Black Tree", "Rotations", "2026-12-10", 0, TODAY, false);

        List<StudyTask> all = Arrays.asList(dueNew, dueDoneToday, overdue, futureNew, resetAfterFail);

        // ALL preserves order
        List<StudyTask> resAll = CardFilterEngine.filter(all, FilterMode.ALL, null, TODAY);
        assertEquals(5, resAll.size());
        assertEquals("t1", resAll.get(0).getId());
        assertEquals("t5", resAll.get(4).getId());

        // DUE: only t1 (t2 already reviewed today, t3 overdue, t4/t5 future)
        List<StudyTask> resDue = CardFilterEngine.filter(all, FilterMode.DUE, "", TODAY);
        assertEquals(1, resDue.size());
        assertEquals("t1", resDue.get(0).getId());

        // OVERDUE: only t3
        List<StudyTask> resOverdue = CardFilterEngine.filter(all, FilterMode.OVERDUE, "", TODAY);
        assertEquals(1, resOverdue.size());
        assertEquals("t3", resOverdue.get(0).getId());

        // NEW: t1 and t4 (excludes t5 because it has lastReviewedDate != null after failed reset)
        List<StudyTask> resNew = CardFilterEngine.filter(all, FilterMode.NEW, "", TODAY);
        assertEquals(2, resNew.size());
        assertEquals("t1", resNew.get(0).getId());
        assertEquals("t4", resNew.get(1).getId());

        // STARRED: t1 and t4
        List<StudyTask> resStarred = CardFilterEngine.filter(all, FilterMode.STARRED, "", TODAY);
        assertEquals(2, resStarred.size());
        assertEquals("t1", resStarred.get(0).getId());
        assertEquals("t4", resStarred.get(1).getId());

        Map<FilterMode, Integer> counts = CardFilterEngine.countByFilter(all, TODAY);
        assertEquals(Integer.valueOf(5), counts.get(FilterMode.ALL));
        assertEquals(Integer.valueOf(1), counts.get(FilterMode.DUE));
        assertEquals(Integer.valueOf(1), counts.get(FilterMode.OVERDUE));
        assertEquals(Integer.valueOf(2), counts.get(FilterMode.NEW));
        assertEquals(Integer.valueOf(2), counts.get(FilterMode.STARRED));
    }

    @Test
    public void searchQueryMatchesTitleAndNotesCaseInsensitivelyAndCombinesWithFilter() {
        StudyTask t1 = makeTask("t1", "AVL Tree", "Self-balancing BST", TODAY, 1, "2026-12-01", true);
        StudyTask t2 = makeTask("t2", "Hash Map", "Collision via chaining", TODAY, 0, null, false);
        StudyTask t3 = makeTask("t3", "Graph BFS", null, TODAY, 0, null, true);

        List<StudyTask> list = Arrays.asList(t1, t2, t3);

        // Matches note text despite null-safe t3
        List<StudyTask> noteMatch = CardFilterEngine.filter(list, FilterMode.ALL, "  CHAINING ", TODAY);
        assertEquals(1, noteMatch.size());
        assertEquals("t2", noteMatch.get(0).getId());

        // Combines STARRED + search on title
        List<StudyTask> combined = CardFilterEngine.filter(list, FilterMode.STARRED, "avl", TODAY);
        assertEquals(1, combined.size());
        assertEquals("t1", combined.get(0).getId());

        // Turkish locale safety (uppercase I matching 'i' in "INDEX" / "BINARY")
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            StudyTask idx = makeTask("t4", "B-Tree Index", "Disk pages", TODAY, 0, null, false);
            List<StudyTask> trMatch = CardFilterEngine.filter(
                    Collections.singletonList(idx), FilterMode.ALL, "INDEX", TODAY);
            assertEquals(1, trMatch.size());
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    public void studyTaskCopyDeepClonesAllTwelveFields() {
        StudyTask original = new StudyTask();
        original.setId("task-99");
        original.setSubjectId("sub-42");
        original.setTitle("CAP Theorem");
        original.setNotes("Consistency, Availability, Partition tolerance");
        original.setNextReview("2026-12-15");
        original.setEaseFactor(2.36);
        original.setIntervalDays(14);
        original.setRepetitions(3);
        original.setLastReviewedDate("2026-12-01");
        original.setCreatedAt(1733712000123L);
        original.setDifficulty(CardDifficulty.HARD);
        original.setStarred(true);

        StudyTask copy = original.copy();
        assertNotSame(original, copy);
        assertEquals("task-99", copy.getId());
        assertEquals("sub-42", copy.getSubjectId());
        assertEquals("CAP Theorem", copy.getTitle());
        assertEquals("Consistency, Availability, Partition tolerance", copy.getNotes());
        assertEquals("2026-12-15", copy.getNextReview());
        assertEquals(2.36, copy.getEaseFactor(), 0.0001);
        assertEquals(14, copy.getIntervalDays());
        assertEquals(3, copy.getRepetitions());
        assertEquals("2026-12-01", copy.getLastReviewedDate());
        assertEquals(1733712000123L, copy.getCreatedAt());
        assertEquals(CardDifficulty.HARD, copy.getDifficulty());
        assertTrue(copy.isStarred());

        // Mutating original does not alter copy
        original.setTitle("Modified");
        original.setSubjectId("other-sub");
        original.setEaseFactor(1.3);
        original.setRepetitions(0);
        original.setDifficulty(CardDifficulty.EASY);
        original.setStarred(false);

        assertEquals("CAP Theorem", copy.getTitle());
        assertEquals("sub-42", copy.getSubjectId());
        assertEquals(2.36, copy.getEaseFactor(), 0.0001);
        assertEquals(3, copy.getRepetitions());
        assertEquals(CardDifficulty.HARD, copy.getDifficulty());
        assertTrue(copy.isStarred());
    }
}
