package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class DietAnalyzerTest {
    private static Set<String> s(String... a) { return new HashSet<>(Arrays.asList(a)); }

    @Test public void emptyDay() {
        DietAnalyzer.Report r = DietAnalyzer.analyze(Collections.<String>emptyList(), s(), s(), 0, 8);
        assertEquals("none", r.band);
    }

    @Test public void balancedDayScoresHigh() {
        DietAnalyzer.Report r = DietAnalyzer.analyze(Arrays.asList("oats", "eggboiled", "apple", "daal", "salad", "palak", "chickengrill", "mixsabzi", "water"), s(), s(), 8, 8);
        assertTrue("score " + r.score, r.score >= 75);
        assertEquals("great", r.band);
    }

    @Test public void junkDayScoresLow() {
        DietAnalyzer.Report r = DietAnalyzer.analyze(Arrays.asList("samosa", "chips", "softdrink", "icecream", "chocolate"), s(), s("diabetes"), 1, 8);
        assertTrue("score " + r.score, r.score < 40);
        assertEquals("low", r.band);
        assertFalse(r.warnings.isEmpty());
        assertFalse(r.tips.isEmpty());
    }

    @Test public void allergenRaisesAlert() {
        DietAnalyzer.Report r = DietAnalyzer.analyze(Arrays.asList("peanuts", "daal"), s("peanut"), s(), 8, 8);
        assertEquals(1, r.alerts.size());
        assertTrue(r.alerts.get(0).contains("Peanut"));
    }

    @Test public void goodForConditionIsNoted() {
        DietAnalyzer.Report r = DietAnalyzer.analyze(Arrays.asList("karela", "daal"), s(), s("diabetes"), 8, 8);
        assertTrue(r.goods.size() >= 2);
    }
}
