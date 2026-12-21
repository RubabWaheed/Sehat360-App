package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class HeartRateProcessorTest {

    private static double[][] synthetic(double bpm, double noise, int seconds, long seed) {
        int n = (int) (seconds * 30);
        double[] t = new double[n], v = new double[n];
        Random rnd = new Random(seed);
        for (int i = 0; i < n; i++) {
            t[i] = i / 30.0;
            v[i] = 200 - 0.8 * Math.sin(2 * Math.PI * (bpm / 60.0) * t[i]) + noise * rnd.nextGaussian();
        }
        return new double[][]{t, v};
    }

    @Test
    public void sine72WithNoiseGives72() {
        double[][] d = synthetic(72, 0.15, 25, 1);
        HeartRateProcessor.Result r = HeartRateProcessor.analyze(d[0], d[1]);
        assertTrue(r.ok);
        assertEquals(72.0, r.bpm, 2.0);
        assertTrue(r.quality >= 60);
    }

    @Test
    public void sine55Gives55() {
        double[][] d = synthetic(55, 0.1, 25, 2);
        HeartRateProcessor.Result r = HeartRateProcessor.analyze(d[0], d[1]);
        assertEquals(55.0, r.bpm, 2.0);
    }

    @Test
    public void flatSignalIsLowQuality() {
        int n = 750;
        double[] t = new double[n], v = new double[n];
        for (int i = 0; i < n; i++) { t[i] = i / 30.0; v[i] = 180; }
        HeartRateProcessor.Result r = HeartRateProcessor.analyze(t, v);
        assertTrue(!r.ok || r.quality < 60);
    }
}
