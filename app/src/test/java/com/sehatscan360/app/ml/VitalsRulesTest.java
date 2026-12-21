package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VitalsRulesTest {
    @Test public void bloodPressureBands() {
        assertEquals("green", VitalsRules.bp(118, 76).level);
        assertEquals("amber", VitalsRules.bp(128, 78).level);
        assertEquals("amber", VitalsRules.bp(118, 84).level);
        assertEquals("red", VitalsRules.bp(150, 85).level);
        assertEquals("red", VitalsRules.bp(130, 95).level);
        assertEquals("bp_low", VitalsRules.bp(85, 55).key);
        assertTrue(VitalsRules.bp(190, 100).urgent);
        assertFalse(VitalsRules.bp(150, 95).urgent);
    }

    @Test public void sugarBands() {
        assertEquals("green", VitalsRules.sugar(90, true).level);
        assertEquals("amber", VitalsRules.sugar(110, true).level);
        assertEquals("red", VitalsRules.sugar(130, true).level);
        assertEquals("green", VitalsRules.sugar(130, false).level); // same number, after a meal
        assertEquals("red", VitalsRules.sugar(210, false).level);
        assertTrue(VitalsRules.sugar(45, true).urgent);
        assertEquals("sugar_low", VitalsRules.sugar(65, true).key);
    }

    @Test public void moodBands() {
        assertEquals("green", VitalsRules.mood(5).level);
        assertEquals("amber", VitalsRules.mood(3).level);
        assertEquals("mood_low", VitalsRules.mood(1).key);
        assertTrue(VitalsRules.validMood(1));
        assertFalse(VitalsRules.validMood(6));
    }

    @Test public void sleepAndValidation() {
        assertEquals("green", VitalsRules.sleep(8).level);
        assertEquals("red", VitalsRules.sleep(4).level);
        assertEquals("amber", VitalsRules.sleep(6).level);
        assertEquals("amber", VitalsRules.sleep(10.5).level);
        assertFalse(VitalsRules.validBp(80, 90));
        assertFalse(VitalsRules.validSugar(5));
        assertTrue(VitalsRules.validWeight(65.5));
        assertFalse(VitalsRules.validSleep(0));
    }
}
