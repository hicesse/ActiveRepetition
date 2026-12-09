package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.TactileSoundPolicy;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TactileSoundPolicyTest {

    @Test
    public void shouldPlaySound_respectsSoundEnabledAndNormalRinger() {
        assertTrue(TactileSoundPolicy.shouldPlaySound(true, true, true));
        assertTrue(TactileSoundPolicy.shouldPlaySound(true, true, false));
        assertFalse(TactileSoundPolicy.shouldPlaySound(false, true, true));
        assertFalse(TactileSoundPolicy.shouldPlaySound(true, false, true));
        assertFalse(TactileSoundPolicy.shouldPlaySound(false, false, false));
    }

    @Test
    public void toneForQuality_mapsPassVsLapseConsistentWithSm2() {
        assertEquals(TactileSoundPolicy.RatingTone.LAPSE, TactileSoundPolicy.toneForQuality(0));
        assertEquals(TactileSoundPolicy.RatingTone.LAPSE, TactileSoundPolicy.toneForQuality(1));
        assertEquals(TactileSoundPolicy.RatingTone.LAPSE, TactileSoundPolicy.toneForQuality(2));
        assertEquals(TactileSoundPolicy.RatingTone.GOOD, TactileSoundPolicy.toneForQuality(3));
        assertEquals(TactileSoundPolicy.RatingTone.GOOD, TactileSoundPolicy.toneForQuality(4));
        assertEquals(TactileSoundPolicy.RatingTone.GOOD, TactileSoundPolicy.toneForQuality(5));
    }

    @Test
    public void clampedScale_boundsWithinSafeRange() {
        assertEquals(0.90f, TactileSoundPolicy.clampedScale(0.50f), 0.0001f);
        assertEquals(0.965f, TactileSoundPolicy.clampedScale(0.965f), 0.0001f);
        assertEquals(1.00f, TactileSoundPolicy.clampedScale(1.25f), 0.0001f);
        assertEquals(1.00f, TactileSoundPolicy.clampedScale(Float.NaN), 0.0001f);
    }

    @Test
    public void clampedScale_handlesNegativeValues() {
        assertEquals(0.90f, TactileSoundPolicy.clampedScale(-1.0f), 0.0001f);
    }
}
