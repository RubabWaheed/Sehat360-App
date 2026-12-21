package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class ScanAnalyzersTest {
    static final int SR = 16000;

    private static short[] noise(int seconds, double amp, long seed) {
        Random r = new Random(seed);
        short[] x = new short[seconds * SR];
        for (int i = 0; i < x.length; i++) x[i] = (short) (r.nextGaussian() * amp);
        return x;
    }

    private static void burst(short[] x, double startSec, double durSec) {
        Random r = new Random(7);
        int s = (int) (startSec * SR), e = (int) ((startSec + durSec) * SR);
        for (int i = s; i < e && i < x.length; i++) {
            double env = Math.exp(-(i - s) / (0.12 * SR));
            x[i] += (short) (r.nextGaussian() * 9000 * env);
        }
    }

    @Test
    public void threeCoughsAreCounted() {
        short[] x = noise(10, 30, 1);
        burst(x, 2.0, 0.3); burst(x, 4.5, 0.3); burst(x, 7.0, 0.3);
        CoughAnalyzer.Result r = CoughAnalyzer.analyze(x, SR);
        assertTrue(r.ok);
        assertEquals(3, r.count);
        assertEquals("green", r.level);
    }

    @Test
    public void silenceGivesNoCough() {
        CoughAnalyzer.Result r = CoughAnalyzer.analyze(noise(10, 20, 2), SR);
        assertFalse(r.ok);
    }

    @Test
    public void quickRunOfCoughsIsCountedOneByOne() {
        // "khan khan khan khan": four coughs only 0.2 s apart used to merge into one long sound
        short[] x = noise(10, 30, 4);
        for (int k = 0; k < 4; k++) burst(x, 2.0 + 0.2 * k, 0.15);
        CoughAnalyzer.Result r = CoughAnalyzer.analyze(x, SR);
        assertTrue(r.ok);
        assertEquals(4, r.count);
    }

    @Test
    public void quietMicrophoneStillWorks() {
        // same three coughs recorded 50 times quieter
        short[] x = noise(10, 0.6, 5);
        for (double t : new double[]{2.0, 4.5, 7.0}) {
            Random rr = new Random(9);
            int s = (int) (t * SR);
            for (int i = 0; i < (int) (0.3 * SR); i++) {
                x[s + i] += (short) Math.round(rr.nextGaussian() * 180 * Math.exp(-i / (0.12 * SR)));
            }
        }
        CoughAnalyzer.Result r = CoughAnalyzer.analyze(x, SR);
        assertTrue(r.ok);
        assertEquals(3, r.count);
    }

    @Test
    public void shortClicksAreNotCoughs() {
        short[] x = noise(10, 30, 6);
        Random rr = new Random(2);
        for (int k = 0; k < 6; k++) {
            int s = (int) ((1 + 1.3 * k) * SR);
            for (int i = 0; i < 60; i++) x[s + i] += (short) (rr.nextGaussian() * 12000 * Math.exp(-i / 12.0));
        }
        assertEquals(0, CoughAnalyzer.analyze(x, SR).count);
    }

    @Test
    public void emptyRoomSaysNoSound() {
        CoughAnalyzer.Result r = CoughAnalyzer.analyze(new short[10 * SR], SR);
        assertFalse(r.ok);
        assertEquals("no sound", r.reason);
    }

    private static short[] tone(double hz, int seconds, double noiseAmp) {
        Random r = new Random(3);
        short[] x = new short[seconds * SR];
        for (int i = 0; i < x.length; i++) {
            double t = i / (double) SR, s = 0;
            for (int h = 1; h <= 5; h++) s += Math.sin(2 * Math.PI * hz * h * t) / h;
            x[i] = (short) (s * 5000 + r.nextGaussian() * noiseAmp);
        }
        return x;
    }

    @Test
    public void steadyToneIsGreen() {
        VoiceAnalyzer.Result r = VoiceAnalyzer.analyze(tone(150, 5, 30), SR);
        assertTrue(r.ok);
        assertEquals(150.0, r.meanPitchHz, 5.0);
        assertEquals("green", r.level);
    }

    @Test
    public void noisyToneIsAmber() {
        VoiceAnalyzer.Result r = VoiceAnalyzer.analyze(tone(150, 5, 4000), SR);
        assertTrue(!r.ok || r.level.equals("amber"));
    }

    @Test
    public void paleAndPinkEyelids() {
        double[] r1 = new double[40], g1 = new double[40], b1 = new double[40];
        double[] r2 = new double[40], g2 = new double[40], b2 = new double[40];
        for (int i = 0; i < 40; i++) {
            r1[i] = 200; g1[i] = 110; b1[i] = 100;   // red share 0.49
            r2[i] = 160; g2[i] = 140; b2[i] = 130;   // red share 0.37
        }
        assertEquals("green", EyelidAnalyzer.analyze(r1, g1, b1).level);
        assertEquals("amber", EyelidAnalyzer.analyze(r2, g2, b2).level);
    }
}
