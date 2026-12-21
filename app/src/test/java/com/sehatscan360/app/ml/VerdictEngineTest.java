package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class VerdictEngineTest {
    private static List<VerdictEngine.Item> items(VerdictEngine.Item... a) {
        return new ArrayList<>(Arrays.asList(a));
    }

    private static boolean has(VerdictEngine.Verdict v, String code) {
        for (VerdictEngine.Reason r : v.reasons) if (r.code.equals(code)) return true;
        return false;
    }

    @Test
    public void noScansGivesNone() {
        VerdictEngine.Verdict v = VerdictEngine.evaluate(items(), null);
        assertEquals("none", v.level);
        assertEquals(4, v.missing.size());
        assertTrue(v.steps.contains("take_first_scan"));
    }

    @Test
    public void allNormalIsGreenWithHighConfidence() {
        VerdictEngine.Verdict v = VerdictEngine.evaluate(items(
                new VerdictEngine.Item("heart", "green", 90, 72, false),
                new VerdictEngine.Item("cough", "green", 80, 3, false),
                new VerdictEngine.Item("eyelid", "green", 85, 0.47, false),
                new VerdictEngine.Item("voice", "green", 90, 0.95, false)), null);
        assertEquals("green", v.level);
        assertEquals(4, v.used);
        assertTrue(v.missing.isEmpty());
        assertEquals(86, v.confidence);
        assertFalse(v.emergency);
    }

    @Test
    public void oneAmberMakesAmber() {
        VerdictEngine.Verdict v = VerdictEngine.evaluate(items(
                new VerdictEngine.Item("heart", "amber", 80, 108, false),
                new VerdictEngine.Item("voice", "green", 90, 0.9, false)), null);
        assertEquals("amber", v.level);
        assertTrue(has(v, "heart_high"));
        assertTrue(v.steps.contains("doctor_if_persist"));
        assertTrue(v.missing.contains("cough"));
    }

    @Test
    public void chestPainIsEmergency() {
        VerdictEngine.Verdict v = VerdictEngine.evaluate(items(
                new VerdictEngine.Item("heart", "green", 90, 80, true)), null);
        assertEquals("red", v.level);
        assertTrue(v.emergency);
        assertEquals("call_now", v.steps.get(0));
        assertTrue(has(v, "chest_pain"));
    }

    @Test
    public void redHeartIsRed() {
        VerdictEngine.Verdict v = VerdictEngine.evaluate(items(
                new VerdictEngine.Item("heart", "red", 80, 135, false)), null);
        assertEquals("red", v.level);
        assertTrue(has(v, "heart_very_high"));
        assertTrue(v.steps.contains("see_doctor"));
    }

    @Test
    public void risingTrendRaisesGreenToAmber() {
        VerdictEngine.Verdict v = VerdictEngine.evaluate(items(
                new VerdictEngine.Item("heart", "green", 90, 96, false)),
                new double[]{66, 68, 67, 70, 94, 98});
        assertEquals("amber", v.level);
        assertTrue(has(v, "trend_up"));
    }

    @Test
    public void flatTrendDoesNothing() {
        VerdictEngine.Verdict v = VerdictEngine.evaluate(items(
                new VerdictEngine.Item("heart", "green", 90, 72, false)),
                new double[]{70, 72, 71, 73, 72, 70});
        assertEquals("green", v.level);
        assertFalse(has(v, "trend_up"));
    }
}
