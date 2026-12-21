package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class HealthScoreTest {
    @Test public void noScansMeansNoScore() {
        assertEquals(-1, HealthScore.compute(new ArrayList<>(), 1, 7));
        List<HealthScore.Entry> old = new ArrayList<>();
        old.add(new HealthScore.Entry("heart", "green", 30));
        assertEquals(-1, HealthScore.compute(old, 1, 7));
    }

    @Test public void allGreenWithHabitsIsFull() {
        List<HealthScore.Entry> l = new ArrayList<>();
        l.add(new HealthScore.Entry("heart", "green", 0));
        l.add(new HealthScore.Entry("cough", "green", 2));
        assertEquals(100, HealthScore.compute(l, 1, 7));
    }

    @Test public void newestPerTypeCountsAndRedLowersScore() {
        List<HealthScore.Entry> l = new ArrayList<>();
        l.add(new HealthScore.Entry("heart", "red", 5));
        l.add(new HealthScore.Entry("heart", "green", 1)); // newer wins
        int good = HealthScore.compute(l, 0, 0);
        l.add(new HealthScore.Entry("bp", "red", 0));
        int worse = HealthScore.compute(l, 0, 0);
        assertEquals(70, good);
        assertTrue(worse < good);
        assertEquals("low", HealthScore.band(worse));
        assertEquals("great", HealthScore.band(90));
    }
}
