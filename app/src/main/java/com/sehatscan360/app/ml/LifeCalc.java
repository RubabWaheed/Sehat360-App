package com.sehatscan360.app.ml;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Small pure calculators for the lifestyle tools: body, heart-rate zones, quit smoking, units, steps, blood groups. */
public final class LifeCalc {
    private LifeCalc() {}

    // ------------------------------------------------------------ body
    public static double whr(double waist, double hip) { return waist / hip; }

    /** WHO style cut-offs: men above 0.90, women above 0.85 raise health risk. */
    public static boolean whrHigh(boolean male, double whr) { return whr > (male ? 0.90 : 0.85); }

    public static double waistToHeight(double waist, double height) { return waist / height; }

    /** Devine formula, in kg. */
    public static double idealWeightKg(boolean male, double cm) {
        double inchesOver60 = Math.max(0, cm / 2.54 - 60);
        return (male ? 50.0 : 45.5) + 2.3 * inchesOver60;
    }

    /** US Navy body-fat estimate, all measures in cm. */
    public static double bodyFatNavy(boolean male, double cm, double waist, double neck, double hip) {
        double v = male
                ? 495 / (1.0324 - 0.19077 * Math.log10(waist - neck) + 0.15456 * Math.log10(cm)) - 450
                : 495 / (1.29579 - 0.35004 * Math.log10(waist + hip - neck) + 0.22100 * Math.log10(cm)) - 450;
        return Math.max(3, Math.min(60, v));
    }

    public static String bodyFatBand(boolean male, double pct) {
        double[] cut = male ? new double[]{6, 14, 18, 25} : new double[]{14, 21, 25, 32}; // essential, athletic, fit, average
        if (pct < cut[0]) return "very low";
        if (pct < cut[1]) return "athletic";
        if (pct < cut[2]) return "fit";
        if (pct < cut[3]) return "average";
        return "high";
    }

    // ------------------------------------------------------------ heart-rate zones
    public static int maxHr(int age) { return (int) Math.round(208 - 0.7 * age); } // Tanaka

    /** Lower and upper bpm for zone 1..5 (50-60, 60-70, 70-80, 80-90, 90-100 percent of max). */
    public static int[] zone(int age, int zone) {
        int m = maxHr(age);
        return new int[]{(int) Math.round(m * (0.4 + 0.1 * zone)), (int) Math.round(m * (0.5 + 0.1 * zone))};
    }

    // ------------------------------------------------------------ quit smoking
    public static final class Quit {
        public final long days;
        public final int avoided;
        public final double saved;

        Quit(long days, int avoided, double saved) {
            this.days = days;
            this.avoided = avoided;
            this.saved = saved;
        }
    }

    public static Quit quit(LocalDate quitDay, LocalDate today, int perDay, double packPrice, int packSize) {
        long d = Math.max(0, ChronoUnit.DAYS.between(quitDay, today));
        int avoided = (int) (d * perDay);
        return new Quit(d, avoided, packSize <= 0 ? 0 : avoided / (double) packSize * packPrice);
    }

    // ------------------------------------------------------------ units
    public static double mgdlToMmol(double mg) { return mg / 18.016; }
    public static double mmolToMgdl(double mm) { return mm * 18.016; }
    public static double cToF(double c) { return c * 9 / 5 + 32; }
    public static double fToC(double f) { return (f - 32) * 5 / 9; }
    public static double kgToLb(double kg) { return kg * 2.20462; }
    public static double lbToKg(double lb) { return lb / 2.20462; }
    public static double cholMgdlToMmol(double mg) { return mg / 38.67; }

    // ------------------------------------------------------------ steps
    /**
     * @param value  sensor reading (steps since the phone was switched on)
     * @return {newBase, stepsToday}. A new day or a phone restart moves the base so counting starts again from zero.
     */
    public static long[] steps(boolean sameDay, long base, long value) {
        if (!sameDay || value < base) base = value;
        return new long[]{base, value - base};
    }

    // ------------------------------------------------------------ blood groups
    public static final String[] GROUPS = {"O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};

    private static boolean abo(String donor, String recipient) {
        String d = donor.replace("+", "").replace("-", ""), r = recipient.replace("+", "").replace("-", "");
        if (d.equals("O")) return true;
        if (d.equals("A")) return r.equals("A") || r.equals("AB");
        if (d.equals("B")) return r.equals("B") || r.equals("AB");
        return r.equals("AB");
    }

    /** Red blood cell donation: Rh negative blood can go to anyone with a matching ABO rule, Rh positive only to Rh positive. */
    public static boolean canDonate(String donor, String recipient) {
        boolean donorPos = donor.endsWith("+"), recPos = recipient.endsWith("+");
        if (donorPos && !recPos) return false;
        return abo(donor, recipient);
    }
}
