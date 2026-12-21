package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NutritionTest {
    @Test public void knownExample() {
        // 30 y, 175 cm, 70 kg man: 10*70+6.25*175-5*30+5 = 1648.75
        Nutrition.Result r = Nutrition.compute(true, 30, 175, 70, 0, 0);
        assertEquals(1649, r.bmr);
        assertEquals(1979, r.kcal);
    }

    @Test public void goalsAndFloor() {
        int keep = Nutrition.compute(false, 25, 160, 60, 1, 0).kcal;
        assertTrue(Nutrition.compute(false, 25, 160, 60, 1, -1).kcal < keep);
        assertTrue(Nutrition.compute(false, 25, 160, 60, 1, 1).kcal > keep);
        assertTrue(Nutrition.compute(false, 70, 150, 40, 0, -1).kcal >= 1200);
    }

    @Test public void validation() {
        assertTrue(Nutrition.valid(30, 170, 70));
        assertFalse(Nutrition.valid(10, 170, 70));
        assertFalse(Nutrition.valid(30, 80, 70));
    }
}
