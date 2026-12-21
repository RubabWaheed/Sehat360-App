package com.sehatscan360.app.ml;

/**
 * Eyelid scan (colour rules, no trained model yet). The user pulls the lower eyelid down and
 * holds it in the frame. We average the red share of the colour: R / (R + G + B). A paler inner
 * eyelid has a lower red share. Strongly affected by light, so the level is never worse than amber.
 * Pure Java.
 */
public final class EyelidAnalyzer {
    public static final class Result {
        public boolean ok;
        public double redShare, brightness, spread;
        public double quality;
        public String level = "none";
        public String reason = "";
    }

    private EyelidAnalyzer() {}

    /** One mean R, G, B per camera frame (0..255). */
    public static Result analyze(double[] r, double[] g, double[] b) {
        Result res = new Result();
        int n = r.length;
        if (n < 20) { res.reason = "too few frames"; return res; }
        double[] share = new double[n];
        double bright = 0;
        for (int i = 0; i < n; i++) {
            double s = r[i] + g[i] + b[i] + 1e-9;
            share[i] = r[i] / s;
            bright += s / 3.0;
        }
        bright /= n;
        double m = 0;
        for (double v : share) m += v;
        m /= n;
        double var = 0;
        for (double v : share) var += (v - m) * (v - m);
        double sd = Math.sqrt(var / n);

        res.redShare = m;
        res.brightness = bright;
        res.spread = sd;
        double q = 100;
        if (bright < 55 || bright > 240) q -= 50;       // too dark or too bright
        q -= Math.min(50, sd / 0.04 * 50);              // camera moved or colour unstable
        res.quality = Math.max(0, q);
        res.ok = true;
        res.level = m >= 0.42 ? "green" : "amber";
        return res;
    }
}
