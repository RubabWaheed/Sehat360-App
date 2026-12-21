package com.sehatscan360.app.ml;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Cough scan (signal rules, no trained model). Counts short, sudden sound bursts in a recording and
 * reports how many there were and how loud. Pure Java.
 *
 * Version 2: a run of coughs ("khan khan khan") used to merge into one long sound and was thrown away.
 * Now every burst is found as its own energy peak, so coughs that follow each other quickly are
 * counted one by one. The recording is judged relative to its own background level, so a quiet
 * phone microphone works as well as a loud one. Long steady sounds and voiced speech are not counted.
 */
public final class CoughAnalyzer {
    public static final class Result {
        public boolean ok;
        public int count;
        public double peakDb, floorDb, avgDurMs;
        public double quality;
        public int[] centres = new int[0];   // sample index of the middle of each counted cough
        public String level = "none";
        public String reason = "";
    }

    private CoughAnalyzer() {}

    /** Below this the microphone heard (almost) nothing, in dB of the pre-emphasised signal. */
    static final double SILENCE_DB = -62;

    public static Result analyze(short[] pcm, int sr) {
        Result r = new Result();
        final int win = sr / 50;          // 20 ms window
        final int hop = sr / 100;         // 10 ms step
        int n = (pcm.length - win) / hop + 1;
        if (n < 100) { r.reason = "too short"; return r; }

        // pre-emphasis removes handling rumble and low hum, keeps the broadband burst of a cough
        double[] e = new double[pcm.length];
        int clipped = 0;
        for (int i = 0; i < pcm.length; i++) {
            e[i] = pcm[i] - (i > 0 ? 0.95 * pcm[i - 1] : 0);
            if (Math.abs(pcm[i]) > 32000) clipped++;
        }
        double[] db = new double[n];
        for (int f = 0; f < n; f++) {
            double sum = 0;
            int off = f * hop;
            for (int i = 0; i < win; i++) sum += e[off + i] * e[off + i];
            db[f] = 20 * Math.log10(Math.sqrt(sum / win) / 32768.0 + 1e-9);
        }
        double[] sorted = db.clone();
        Arrays.sort(sorted);
        r.floorDb = sorted[(int) (n * 0.25)];
        r.peakDb = sorted[n - 1];
        double snr = r.peakDb - r.floorDb;
        if (r.peakDb < SILENCE_DB) { r.reason = "no sound"; return r; }

        double q = Math.max(0, Math.min(100, (snr - 6) / 20.0 * 100));
        if (r.floorDb > -30) q -= 20;                         // very noisy room
        if (clipped > pcm.length * 0.01) q -= 15;             // too loud, distorted
        r.quality = Math.max(0, Math.min(100, q));
        if (snr < 8) { r.reason = "no clear sound"; return r; }

        // smooth over 3 steps (30 ms)
        double[] s = new double[n];
        for (int f = 0; f < n; f++) {
            double a = db[Math.max(0, f - 1)], b = db[f], c = db[Math.min(n - 1, f + 1)];
            s[f] = (a + b + c) / 3;
        }
        double thr = r.floorDb + Math.max(9, Math.min(18, 0.4 * snr));

        // local maxima that clearly stand out from their surroundings
        List<Integer> peaks = new ArrayList<>();
        for (int f = 1; f < n - 1; f++) {
            if (s[f] < thr || s[f] < s[f - 1] || s[f] <= s[f + 1]) continue;
            double leftBase = s[f], rightBase = s[f];
            for (int k = f - 1; k >= Math.max(0, f - 40) && s[k] <= s[f]; k--) leftBase = Math.min(leftBase, s[k]);
            for (int k = f + 1; k <= Math.min(n - 1, f + 40) && s[k] <= s[f]; k++) rightBase = Math.min(rightBase, s[k]);
            double prominence = s[f] - Math.max(leftBase, rightBase);
            if (prominence < 5) continue;
            peaks.add(f);
        }
        // two peaks closer than 150 ms are one cough: keep the louder
        List<Integer> kept = new ArrayList<>();
        for (int p : peaks) {
            if (!kept.isEmpty() && p - kept.get(kept.size() - 1) < 15) {
                if (s[p] > s[kept.get(kept.size() - 1)]) kept.set(kept.size() - 1, p);
            } else kept.add(p);
        }

        List<Integer> mids = new ArrayList<>();
        double durSum = 0;
        for (int p : kept) {
            // width of the burst on the unsmoothed curve: how long it stays within 10 dB of its peak
            int top = p;
            for (int k = Math.max(0, p - 1); k <= Math.min(n - 1, p + 1); k++) if (db[k] > db[top]) top = k;
            int a = top, b = top;
            while (a > 0 && db[a - 1] > db[top] - 10) a--;
            while (b < n - 1 && db[b + 1] > db[top] - 10) b++;
            double widthMs = (b - a + 1) * 10.0;
            if (widthMs < 60 || widthMs > 700) continue;      // click or long steady sound
            int centre = p * hop + win / 2;
            if (periodicity(pcm, centre, sr) > 0.8) continue; // clearly voiced (speech, humming)
            mids.add(centre);
            durSum += Math.min(widthMs, 500);
        }
        r.count = mids.size();
        r.centres = new int[mids.size()];
        for (int i = 0; i < mids.size(); i++) r.centres[i] = mids.get(i);
        r.avgDurMs = r.count > 0 ? durSum / r.count : 0;

        if (r.count == 0) { r.reason = "no cough found"; return r; }
        r.ok = true;
        r.level = r.count >= 10 ? "red" : r.count >= 6 ? "amber" : "green";
        return r;
    }

    /** Strength of a repeating pattern in the 70 to 400 Hz range around a sample (0 = noise, 1 = pure tone). */
    static double periodicity(short[] pcm, int centre, int sr) {
        int len = sr / 25;                               // 40 ms
        int from = Math.max(0, centre - len / 2), to = Math.min(pcm.length, from + len);
        int minLag = sr / 400, maxLag = sr / 70;
        if (to - from < maxLag * 2) return 0;
        double r0 = 0;
        for (int i = from; i < to; i++) r0 += (double) pcm[i] * pcm[i];
        if (r0 <= 0) return 0;
        double best = 0;
        for (int lag = minLag; lag <= maxLag; lag++) {
            double c = 0;
            for (int i = from; i + lag < to; i++) c += (double) pcm[i] * pcm[i + lag];
            best = Math.max(best, c / r0);
        }
        return best;
    }
}
