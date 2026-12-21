package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;

public class LifeCalcTest {
    @Test public void bodyNumbers() {
        assertEquals(0.89, LifeCalc.whr(89, 100), 1e-9);
        assertFalse(LifeCalc.whrHigh(true, 0.89));
        assertTrue(LifeCalc.whrHigh(false, 0.89));
        assertEquals(0.5, LifeCalc.waistToHeight(85, 170), 1e-9);
        assertEquals(70.7, LifeCalc.idealWeightKg(true, 175.26), 0.2); // 69 in: 50 + 2.3*9
        double bf = LifeCalc.bodyFatNavy(true, 175, 85, 38, 0);
        assertTrue("male navy " + bf, bf > 12 && bf < 24);
        double bff = LifeCalc.bodyFatNavy(false, 162, 75, 32, 98);
        assertTrue("female navy " + bff, bff > 18 && bff < 38);
    }

    @Test public void zonesAndUnits() {
        assertEquals(187, LifeCalc.maxHr(30)); // 208 - 21
        assertEquals(94, LifeCalc.zone(30, 1)[0]);
        assertEquals(112, LifeCalc.zone(30, 1)[1]);
        assertEquals(5.55, LifeCalc.mgdlToMmol(100), 0.01);
        assertEquals(98.6, LifeCalc.cToF(37), 0.01);
        assertEquals(37, LifeCalc.fToC(98.6), 0.01);
        assertEquals(1000, Math.round(LifeCalc.kgToLb(LifeCalc.lbToKg(1000))));
    }

    @Test public void quitAndSteps() {
        LifeCalc.Quit q = LifeCalc.quit(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 11), 10, 400, 20);
        assertEquals(10, q.days);
        assertEquals(100, q.avoided);
        assertEquals(2000, q.saved, 1e-6);
        long[] s = LifeCalc.steps(true, 1000, 1800);
        assertEquals(800, s[1]);
        assertEquals(0, LifeCalc.steps(false, 1000, 1800)[1]);   // new day
        assertEquals(0, LifeCalc.steps(true, 5000, 40)[1]);      // phone restarted
    }

    @Test public void bloodGroups() {
        assertTrue(LifeCalc.canDonate("O-", "AB+"));
        assertTrue(LifeCalc.canDonate("O-", "O-"));
        assertFalse(LifeCalc.canDonate("A+", "A-"));
        assertTrue(LifeCalc.canDonate("A-", "AB+"));
        assertFalse(LifeCalc.canDonate("B+", "A+"));
        assertTrue(LifeCalc.canDonate("AB+", "AB+"));
        assertFalse(LifeCalc.canDonate("AB+", "O+"));
    }
}
