package com.sehatscan360.app.ml;

/**
 * Simple, widely used reference ranges for manually entered vitals. These are general adult ranges
 * for awareness only, not a diagnosis. Pure Java so it can be unit tested.
 */
public final class VitalsRules {
    /** level = green/amber/red, key = suffix of the string resource "vit_&lt;key&gt;". */
    public static final class Result {
        public final String level, key;
        public final boolean urgent;

        Result(String level, String key, boolean urgent) {
            this.level = level;
            this.key = key;
            this.urgent = urgent;
        }
    }

    private VitalsRules() {}

    public static boolean validBp(int sys, int dia) { return sys >= 60 && sys <= 260 && dia >= 30 && dia <= 160 && sys > dia; }

    public static boolean validSugar(int mgdl) { return mgdl >= 20 && mgdl <= 600; }

    public static boolean validWeight(double kg) { return kg >= 20 && kg <= 300; }

    public static boolean validSleep(double h) { return h >= 0.5 && h <= 16; }

    public static Result bp(int sys, int dia) {
        if (sys >= 180 || dia >= 120) return new Result("red", "bp_crisis", true);
        if (sys >= 140 || dia >= 90) return new Result("red", "bp_high", false);
        if (sys < 90 || dia < 60) return new Result("amber", "bp_low", false);
        if (sys >= 120 || dia >= 80) return new Result("amber", "bp_elevated", false);
        return new Result("green", "bp_normal", false);
    }

    /** mg/dL. Fasting: 70-99 normal, 100-125 raised, 126+ high. After a meal / random: 70-139 normal, 140-199 raised, 200+ high. */
    public static Result sugar(int mgdl, boolean fasting) {
        if (mgdl < 54) return new Result("red", "sugar_verylow", true);
        if (mgdl < 70) return new Result("amber", "sugar_low", false);
        int raised = fasting ? 100 : 140, high = fasting ? 126 : 200;
        if (mgdl >= 400) return new Result("red", "sugar_veryhigh", true);
        if (mgdl >= high) return new Result("red", "sugar_high", false);
        if (mgdl >= raised) return new Result("amber", "sugar_raised", false);
        return new Result("green", "sugar_normal", false);
    }

    public static Result sleep(double hours) {
        if (hours < 5) return new Result("red", "sleep_short", false);
        if (hours < 7) return new Result("amber", "sleep_low", false);
        if (hours <= 9) return new Result("green", "sleep_good", false);
        return new Result("amber", "sleep_long", false);
    }

    public static boolean validMood(int m) { return m >= 1 && m <= 5; }

    /** 1 = very low, 5 = great. */
    public static Result mood(int m) {
        if (m >= 4) return new Result("green", "mood_good", false);
        if (m == 3) return new Result("amber", "mood_ok", false);
        return new Result("amber", "mood_low", false);
    }

    public static Result weight() { return new Result("green", "weight_saved", false); }
}
