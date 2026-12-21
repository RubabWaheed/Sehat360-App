package com.sehatscan360.app.ml;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Voice check (signal rules, no trained model yet). The user says a long "aaah". We measure how
 * steady the pitch is and how clear the tone is (a rough, breathy voice scores lower). Pure Java.
 * The level is never worse than amber: a phone microphone cannot tell a real voice problem.
 */
public final class VoiceAnalyzer {
    public static final class Result {
        public boolean ok;
        public double meanPitchHz, pitchVarPct, clarity, ampVarPct, voicedSeconds;
        public double quality;
        public String level = "none";
        public String reason = "";
    }

    private VoiceAnalyzer() {}

    public static Result analyze(short[] pcm, int sr) {
        Result r = new Result();
        int frame = sr * 40 / 1000, hop = sr * 20 / 1000;
        int minLag = sr / 400, maxLag = sr / 70;
        int n = (pcm.length - frame) / hop;
        if (n < 50) { r.reason = "too short"; return r; }

        double[] db = new double[n];
        for (int f = 0; f < n; f++) {
            double sum = 0;
            for (int i = 0; i < frame; i++) {
                double s = pcm[f * hop + i];
                sum += s * s;
            }
            db[f] = 20 * Math.log10(Math.sqrt(sum / frame) / 32768.0 + 1e-9);
        }
        double[] sorted = db.clone();
        Arrays.sort(sorted);
        double floor = sorted[(int) (n * 0.15)];
        // frames count as voice if clearly above the background, or within 20 dB of the loudest frame
        double gate = Math.max(-55, Math.min(floor + 12, sorted[n - 1] - 20));

        List<Double> pitch = new ArrayList<>(), clarity = new ArrayList<>(), amp = new ArrayList<>();
        for (int f = 0; f < n; f++) {
            if (db[f] < gate) continue;
            double bestR = 0;
            int bestLag = 0;
            double[] rs = new double[maxLag + 2];
            for (int lag = minLag; lag <= maxLag + 1; lag++) {
                double xy = 0, xx = 0, yy = 0;
                int off = f * hop;
                for (int i = 0; i + lag < frame; i++) {
                    double a = pcm[off + i], b = pcm[off + i + lag];
                    xy += a * b; xx += a * a; yy += b * b;
                }
                double rr = xy / (Math.sqrt(xx * yy) + 1e-9);
                rs[lag] = rr;
                if (lag <= maxLag && rr > bestR) { bestR = rr; bestLag = lag; }
            }
            if (bestR < 0.5) continue;
            // avoid octave errors: take the shortest lag that is a peak and nearly as strong as the best
            for (int lag = minLag + 1; lag < maxLag; lag++) {
                if (rs[lag] >= 0.9 * bestR && rs[lag] >= rs[lag - 1] && rs[lag] >= rs[lag + 1]) {
                    bestLag = lag;
                    bestR = rs[lag];
                    break;
                }
            }
            if (bestLag <= minLag || bestLag >= maxLag) continue;
            double a = rs[bestLag - 1], b = rs[bestLag], c = rs[bestLag + 1];
            double denom = a - 2 * b + c;
            double shift = denom == 0 ? 0 : 0.5 * (a - c) / denom;
            pitch.add(sr / (bestLag + shift));
            clarity.add(bestR);
            amp.add(Math.pow(10, db[f] / 20.0));
        }
        r.voicedSeconds = pitch.size() * 0.02;
        double noise = floor > -35 ? 30 : 0;
        r.quality = Math.max(0, Math.min(100, r.voicedSeconds / 3.0 * 100 - noise));
        if (pitch.size() < 100) { r.reason = "too little voice"; return r; }

        double mp = mean(pitch);
        r.meanPitchHz = mp;
        // pitch change between neighbouring frames, as a share of the mean pitch
        double dsum = 0;
        for (int i = 1; i < pitch.size(); i++) dsum += Math.abs(pitch.get(i) - pitch.get(i - 1));
        r.pitchVarPct = dsum / (pitch.size() - 1) / mp * 100;
        double asum = 0;
        for (int i = 1; i < amp.size(); i++) asum += Math.abs(amp.get(i) - amp.get(i - 1));
        r.ampVarPct = asum / (amp.size() - 1) / mean(amp) * 100;
        r.clarity = mean(clarity);

        r.ok = true;
        r.level = (r.clarity >= 0.8 && r.pitchVarPct <= 3.0) ? "green" : "amber";
        return r;
    }

    private static double mean(List<Double> v) {
        double s = 0;
        for (double d : v) s += d;
        return s / v.size();
    }
}
