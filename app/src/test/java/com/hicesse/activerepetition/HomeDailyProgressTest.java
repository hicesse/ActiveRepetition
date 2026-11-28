package com.hicesse.activerepetition;

import com.hicesse.activerepetition.ui.HomeDailyProgress;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit tests for HomeDailyProgress: single source of truth for the Home daily progress ring,
 * hero copy/CTA agreement, TalkBack description, and empty "Due today" message.
 */
public class HomeDailyProgressTest {

    @Test
    public void doneWithOverdueWaitingIsNotFullAndMatchesHeadline() {
        HomeDailyProgress p = HomeDailyProgress.compute(13, 0, 2);

        assertEquals(13, p.done);
        assertEquals(0, p.dueToday);
        assertEquals(2, p.overdue);
        assertEquals(2, p.waiting);
        assertEquals(15, p.total);
        assertTrue(p.isRingVisible());
        assertFalse(p.isFull());
        assertEquals(13f / 15f, p.getFraction(), 0.0001f);
        assertEquals("13/15", p.getRatioLabel());
        assertEquals("13 of 15 cards done today, 2 overdue", p.getRingContentDescription());

        assertEquals(HomeDailyProgress.HeroState.OVERDUE_ONLY, p.heroState);
        assertTrue(p.hasHeroBigNumber());
        assertEquals("2", p.getHeroBigNumber());
        assertTrue(p.isOverdueOnly());
        assertEquals("overdue cards waiting", p.getHeroHeadline());
        assertEquals("Catch up overdue", p.getHeroCtaLabel());
        assertEquals("Nothing due today, but 2 overdue.", p.getEmptyDueTodayMessage());
    }

    @Test
    public void allDoneNothingWaitingIsFullAndCaughtUp() {
        HomeDailyProgress p = HomeDailyProgress.compute(13, 0, 0);

        assertEquals(13, p.done);
        assertEquals(13, p.total);
        assertEquals(0, p.waiting);
        assertTrue(p.isRingVisible());
        assertTrue(p.isFull());
        assertEquals(1.0f, p.getFraction(), 0.0001f);
        assertEquals("13/13", p.getRatioLabel());
        assertEquals("13 of 13 cards done today", p.getRingContentDescription());

        assertEquals(HomeDailyProgress.HeroState.CAUGHT_UP, p.heroState);
        assertFalse(p.hasHeroBigNumber());
        assertEquals("All caught up.", p.getHeroHeadline());
        assertNull(p.getHeroCtaLabel());
        assertEquals("Nothing else due today.", p.getEmptyDueTodayMessage());
    }

    @Test
    public void dueTodayOnlyShowsBeginReviewAndZeroOfThree() {
        HomeDailyProgress p = HomeDailyProgress.compute(0, 3, 0);

        assertEquals(0, p.done);
        assertEquals(3, p.total);
        assertEquals(3, p.waiting);
        assertTrue(p.isRingVisible());
        assertFalse(p.isFull());
        assertEquals(0f, p.getFraction(), 0.0001f);
        assertEquals("0/3", p.getRatioLabel());
        assertEquals("0 of 3 cards done today", p.getRingContentDescription());

        assertEquals(HomeDailyProgress.HeroState.DUE_TODAY, p.heroState);
        assertTrue(p.hasHeroBigNumber());
        assertEquals("3", p.getHeroBigNumber());
        assertFalse(p.isOverdueOnly());
        assertEquals("cards due today", p.getHeroHeadline());
        assertEquals("Begin review", p.getHeroCtaLabel());
    }

    @Test
    public void mixedDueTodayAndOverdueCountsAllWaitingInRingAndHeadline() {
        HomeDailyProgress p = HomeDailyProgress.compute(5, 2, 4);

        assertEquals(5, p.done);
        assertEquals(2, p.dueToday);
        assertEquals(4, p.overdue);
        assertEquals(6, p.waiting);
        assertEquals(11, p.total);
        assertTrue(p.isRingVisible());
        assertFalse(p.isFull());
        assertEquals(5f / 11f, p.getFraction(), 0.0001f);
        assertEquals("5/11", p.getRatioLabel());
        assertEquals("5 of 11 cards done today, 4 overdue", p.getRingContentDescription());

        assertEquals(HomeDailyProgress.HeroState.MIXED_WAITING, p.heroState);
        assertTrue(p.hasHeroBigNumber());
        assertEquals("6", p.getHeroBigNumber());
        assertFalse(p.isOverdueOnly());
        assertEquals("cards waiting, 4 overdue", p.getHeroHeadline());
        assertEquals("Begin review", p.getHeroCtaLabel());
    }

    @Test
    public void zeroTotalHidesRing() {
        HomeDailyProgress p = HomeDailyProgress.compute(0, 0, 0);

        assertEquals(0, p.done);
        assertEquals(0, p.total);
        assertEquals(0, p.waiting);
        assertFalse(p.isRingVisible());
        assertFalse(p.isFull());
        assertEquals(0f, p.getFraction(), 0.0001f);
        assertEquals("0", p.getRatioLabel());
        assertEquals("No cards scheduled today", p.getRingContentDescription());

        assertEquals(HomeDailyProgress.HeroState.EMPTY_ZERO, p.heroState);
        assertFalse(p.hasHeroBigNumber());
        assertEquals("All caught up.", p.getHeroHeadline());
        assertNull(p.getHeroCtaLabel());
        assertEquals("Nothing due today.", p.getEmptyDueTodayMessage());
    }

    @Test
    public void overdueOnlyWithZeroDoneShowsZeroOfTwo() {
        HomeDailyProgress p = HomeDailyProgress.compute(0, 0, 2);

        assertEquals(0, p.done);
        assertEquals(2, p.total);
        assertEquals(2, p.waiting);
        assertTrue(p.isRingVisible());
        assertFalse(p.isFull());
        assertEquals(0f, p.getFraction(), 0.0001f);
        assertEquals("0/2", p.getRatioLabel());
        assertEquals("0 of 2 cards done today, 2 overdue", p.getRingContentDescription());

        assertEquals(HomeDailyProgress.HeroState.OVERDUE_ONLY, p.heroState);
        assertTrue(p.hasHeroBigNumber());
        assertEquals("2", p.getHeroBigNumber());
        assertTrue(p.isOverdueOnly());
        assertEquals("overdue cards waiting", p.getHeroHeadline());
        assertEquals("Catch up overdue", p.getHeroCtaLabel());
        assertEquals("Nothing due today, but 2 overdue.", p.getEmptyDueTodayMessage());
    }

    @Test
    public void singularCopyAndNegativeClamping() {
        HomeDailyProgress oneDue = HomeDailyProgress.compute(0, 1, 0);
        assertEquals("1", oneDue.getHeroBigNumber());
        assertEquals("card due today", oneDue.getHeroHeadline());
        assertEquals("0 of 1 card done today", oneDue.getRingContentDescription());

        HomeDailyProgress oneOverdue = HomeDailyProgress.compute(0, 0, 1);
        assertEquals("1", oneOverdue.getHeroBigNumber());
        assertEquals("overdue card waiting", oneOverdue.getHeroHeadline());
        assertEquals("0 of 1 card done today, 1 overdue", oneOverdue.getRingContentDescription());

        HomeDailyProgress negative = HomeDailyProgress.compute(-3, -1, -2);
        assertEquals(0, negative.total);
        assertFalse(negative.isRingVisible());
    }
}
