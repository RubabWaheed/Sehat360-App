package com.sehatscan360.app.ml;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Heart rate from the camera: turns the mean red value of each frame into BPM (section 10.1).
 * Pure Java (no Android classes) so it can be unit tested on a PC.
 *
 * Steps: resample to 30 Hz, invert, remove slow drift, normalise, band-pass 0.7-3.5 Hz
 * (zero phase), find peaks, BPM from the median beat interval, cross-check with a frequency
 * analysis, then a quality score from 0 to 100.
 */
public final class HeartRateProcessor {
    public static final double FS = 30.0;

    public static final class Result {
        public boolean ok;
        public double bpm;
        public double fftBpm;
        public double quality;
        public double hrvMs;
        public int validIbis;
        public float[] wave = new float[0];
        public String reason = "";
    }

    private HeartRateProcessor() {}

    /**
     * @param tSec time of each sample in seconds (increasing)
     * @param red  mean red value of each sample
     */
    public static Result analyze(double[] tSec, double[] red) {
        Result r = new Result();
        if (tSec.length < 2 || tSec.length != red.length) {
            r.reason = "too few samples";
            return r;
        }
        double span = tSec[tSec.length - 1] - tSec[0];
        if (span < 5.0) {
            r.reason = "too short";
            return r;
        }
        double fingerShare = fingerShare(tSec, span);

        double[] x = resample(tSec, red);
        for (int i = 0; i < x.length; i++) x[i] = -x[i];        // blood absorbs red: beats are dips
        x = detrend(x, (int) Math.round(1.5 * FS));
        x = normalise(x);
        x = filtfilt(filtfilt(x, highpass(0.7), 0), lowpass(3.5), 0);

        int trim = (int) FS;                                        // drop filter edge effects
        if (x.length <= 2 * trim + 30) {
            r.reason = "too short";
            return r;
        }
        double[] y = Arrays.copyOfRange(x, trim, x.length - trim);
        double sd = std(y);
        if (sd < 1e-9) {
            r.reason = "flat signal";
            return r;
        }

        // peaks: local maxima above 0.5 * sd, at least 0.33 s apart
        List<Integer> peaks = new ArrayList<>();
        double thr = 0.5 * sd;
        int minDist = (int) Math.round(0.33 * FS);
        for (int i = 1; i < y.length - 1; i++) {
            if (y[i] > thr && y[i] > y[i - 1] && y[i] >= y[i + 1]) {
                if (!peaks.isEmpty() && i - peaks.get(peaks.size() - 1) < minDist) {
                    if (y[i] > y[peaks.get(peaks.size() - 1)]) peaks.set(peaks.size() - 1, i);
                } else {
                    peaks.add(i);
                }
            }
        }
        if (peaks.size() < 4) {
            r.reason = "no clear beats";
            r.wave = downsample(y, 300);
            return r;
        }

        // inter-beat intervals, drop those >30% away from the median
        double[] ibi = new double[peaks.size() - 1];
        for (int i = 0; i < ibi.length; i++) ibi[i] = (peakPos(y, peaks.get(i + 1)) - peakPos(y, peaks.get(i))) / FS;
        double med = median(ibi);
        boolean[] valid = new boolean[ibi.length];
        List<Double> good = new ArrayList<>();
        for (int i = 0; i < ibi.length; i++) {
            valid[i] = Math.abs(ibi[i] - med) <= 0.3 * med;
            if (valid[i]) good.add(ibi[i]);
        }
        r.validIbis = good.size();
        double[] g = new double[good.size()];
        for (int i = 0; i < g.length; i++) g[i] = good.get(i);
        if (g.length < 3) {
            r.reason = "irregular beats";
            r.wave = downsample(y, 300);
            return r;
        }
        r.bpm = 60.0 / median(g);

        // HRV (RMSSD) over neighbouring valid intervals
        double sum = 0;
        int cnt = 0;
        for (int i = 0; i + 1 < ibi.length; i++) {
            if (valid[i] && valid[i + 1]) {
                double d = (ibi[i + 1] - ibi[i]) * 1000.0;
                sum += d * d;
                cnt++;
            }
        }
        r.hrvMs = cnt > 0 ? Math.sqrt(sum / cnt) : 0;

        // cross-check with a frequency scan of the same signal
        double bestF = 0, bestP = -1, total = 0;
        int nf = (int) Math.round((3.5 - 0.7) / 0.01) + 1;
        double[] power = new double[nf];
        for (int k = 0; k < nf; k++) {
            double f = 0.7 + 0.01 * k;
            double re = 0, im = 0, w = 2 * Math.PI * f / FS;
            for (int n = 0; n < y.length; n++) {
                re += y[n] * Math.cos(w * n);
                im -= y[n] * Math.sin(w * n);
            }
            power[k] = re * re + im * im;
            total += power[k];
            if (power[k] > bestP) {
                bestP = power[k];
                bestF = f;
            }
        }
        double near = 0;
        for (int k = 0; k < nf; k++) {
            if (Math.abs((0.7 + 0.01 * k) - bestF) <= 0.15) near += power[k];
        }
        double snr = total > 0 ? near / total : 0;
        r.fftBpm = bestF * 60.0;
        // when beat counting and the frequency scan disagree but the spectrum is clean, trust the spectrum
        if (Math.abs(r.bpm - r.fftBpm) > 8 && snr >= 0.5) r.bpm = r.fftBpm;

        // quality: 50% SNR, 30% share of valid beats, 20% finger-on time
        double q = Math.min(1.0, snr / 0.5) * 50.0
                + ((double) r.validIbis / ibi.length) * 30.0
                + fingerShare * 20.0;
        if (Math.abs(r.bpm - r.fftBpm) > 8) q -= 20.0;
        r.quality = Math.max(0, Math.min(100, q));
        r.wave = downsample(y, 300);
        r.ok = r.bpm >= 40 && r.bpm <= 220;
        if (!r.ok) r.reason = "out of range";
        return r;
    }

    /** Peak position refined to a fraction of a sample (parabola through the three points around it). */
    static double peakPos(double[] y, int i) {
        if (i <= 0 || i >= y.length - 1) return i;
        double d = y[i - 1] - 2 * y[i] + y[i + 1];
        if (Math.abs(d) < 1e-12) return i;
        double off = 0.5 * (y[i - 1] - y[i + 1]) / d;
        return i + Math.max(-0.5, Math.min(0.5, off));
    }

    /** Share of time without gaps longer than 0.25 s (finger on the lens). */
    static double fingerShare(double[] t, double span) {
        double gaps = 0;
        for (int i = 1; i < t.length; i++) {
            double d = t[i] - t[i - 1];
            if (d > 0.25) gaps += d;
        }
        return Math.max(0, 1.0 - gaps / span);
    }

    static double[] resample(double[] t, double[] v) {
        int n = t.length;
        int m = (int) Math.floor((t[n - 1] - t[0]) * FS);
        double[] out = new double[Math.max(m, 0)];
        int j = 0;
        for (int i = 0; i < m; i++) {
            double ti = t[0] + i / FS;
            while (j < n - 2 && t[j + 1] < ti) j++;
            double t0 = t[j], t1 = t[j + 1];
            double a = (t1 == t0) ? 0 : (ti - t0) / (t1 - t0);
            out[i] = v[j] + a * (v[j + 1] - v[j]);
        }
        return out;
    }

    static double[] detrend(double[] x, int win) {
        int n = x.length;
        double[] pre = new double[n + 1];
        for (int i = 0; i < n; i++) pre[i + 1] = pre[i] + x[i];
        double[] out = new double[n];
        int h = win / 2;
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - h), b = Math.min(n, i + h + 1);
            out[i] = x[i] - (pre[b] - pre[a]) / (b - a);
        }
        return out;
    }

    static double[] normalise(double[] x) {
        double sd = std(x);
        double[] out = new double[x.length];
        if (sd < 1e-9) return out;
        for (int i = 0; i < x.length; i++) out[i] = x[i] / sd;
        return out;
    }

    // 2nd-order Butterworth sections (RBJ biquad form, Q = 0.7071)
    static double[] lowpass(double fc) {
        double w0 = 2 * Math.PI * fc / FS, c = Math.cos(w0), al = Math.sin(w0) / (2 * 0.70710678);
        double a0 = 1 + al;
        return new double[]{(1 - c) / 2 / a0, (1 - c) / a0, (1 - c) / 2 / a0, -2 * c / a0, (1 - al) / a0};
    }

    static double[] highpass(double fc) {
        double w0 = 2 * Math.PI * fc / FS, c = Math.cos(w0), al = Math.sin(w0) / (2 * 0.70710678);
        double a0 = 1 + al;
        return new double[]{(1 + c) / 2 / a0, -(1 + c) / a0, (1 + c) / 2 / a0, -2 * c / a0, (1 - al) / a0};
    }

    private static double[] biquad(double[] x, double[] k) {
        double[] y = new double[x.length];
        double x1 = 0, x2 = 0, y1 = 0, y2 = 0;
        for (int i = 0; i < x.length; i++) {
            double o = k[0] * x[i] + k[1] * x1 + k[2] * x2 - k[3] * y1 - k[4] * y2;
            y[i] = o;
            x2 = x1; x1 = x[i];
            y2 = y1; y1 = o;
        }
        return y;
    }

    /** Filter forward then backward so the result has no time shift. */
    static double[] filtfilt(double[] x, double[] k, int unused) {
        double[] y = biquad(x, k);
        reverse(y);
        y = biquad(y, k);
        reverse(y);
        return y;
    }

    private static void reverse(double[] a) {
        for (int i = 0, j = a.length - 1; i < j; i++, j--) {
            double t = a[i]; a[i] = a[j]; a[j] = t;
        }
    }

    static double std(double[] x) {
        if (x.length == 0) return 0;
        double m = 0;
        for (double v : x) m += v;
        m /= x.length;
        double s = 0;
        for (double v : x) s += (v - m) * (v - m);
        return Math.sqrt(s / x.length);
    }

    static double median(double[] a) {
        double[] c = a.clone();
        Arrays.sort(c);
        int n = c.length;
        return n % 2 == 1 ? c[n / 2] : (c[n / 2 - 1] + c[n / 2]) / 2.0;
    }

    private static float[] downsample(double[] y, int max) {
        int step = Math.max(1, (int) Math.ceil(y.length / (double) max));
        int n = y.length / step;
        float[] out = new float[n];
        for (int i = 0; i < n; i++) out[i] = (float) y[i * step];
        return out;
    }
}
