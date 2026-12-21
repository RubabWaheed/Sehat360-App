package com.sehatscan360.app.ml;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The "AI" verdict: combines the latest scan of each type (and the heart-rate trend) into ONE clear
 * answer with reasons, next steps and a confidence score. It is a transparent rule engine, so every
 * sentence can be explained. It never diagnoses: the worst advice is "see a doctor". Pure Java.
 */
public final class VerdictEngine {
    public static final String GREEN = "green", AMBER = "amber", RED = "red", NONE = "none";
    public static final String[] TYPES = {"heart", "cough", "eyelid", "voice"};

    /** The latest good scan of one type. value: bpm / cough count / red share / voice clarity (0..1). */
    public static final class Item {
        public String type, level;
        public int quality;
        public double value;
        public boolean chestPain;

        public Item(String type, String level, int quality, double value, boolean chestPain) {
            this.type = type;
            this.level = level;
            this.quality = quality;
            this.value = value;
            this.chestPain = chestPain;
        }
    }

    /** One line of explanation. code selects the sentence, value fills its number. */
    public static final class Reason {
        public final String code, level;
        public final double value;

        Reason(String code, String level, double value) {
            this.code = code;
            this.level = level;
            this.value = value;
        }
    }

    public static final class Verdict {
        public String level = NONE;
        public final List<Reason> reasons = new ArrayList<>();
        public final List<String> steps = new ArrayList<>();
        public final List<String> missing = new ArrayList<>();
        public int used, confidence;
        public boolean emergency;
    }

    private VerdictEngine() {}

    /**
     * @param latest      newest usable scan of each type (any order, at most one per type)
     * @param recentHeart resting heart-rate readings of the last 7 days, oldest first
     */
    public static Verdict evaluate(List<Item> latest, double[] recentHeart) {
        Verdict v = new Verdict();
        Set<String> steps = new LinkedHashSet<>();
        String worst = NONE;
        int qualitySum = 0;

        for (Item it : latest) {
            v.used++;
            qualitySum += it.quality;
            worst = worse(worst, it.level);
            if (it.chestPain) {          // chest pain or trouble breathing always means: see a doctor now
                v.emergency = true;
                worst = RED;
            }
            switch (it.type) {
                case "heart": heart(it, v, steps); break;
                case "cough": cough(it, v, steps); break;
                case "eyelid": eyelid(it, v, steps); break;
                case "voice": voice(it, v, steps); break;
                default: break;
            }
        }

        // trend: the last 2 readings against the earlier ones
        if (recentHeart != null && recentHeart.length >= 4) {
            int n = recentHeart.length;
            double last = (recentHeart[n - 1] + recentHeart[n - 2]) / 2.0, before = 0;
            for (int i = 0; i < n - 2; i++) before += recentHeart[i];
            before /= (n - 2);
            double diff = last - before;
            if (diff >= 12) {
                v.reasons.add(new Reason("trend_up", AMBER, diff));
                worst = worse(worst, AMBER);
                steps.add("check_trend");
            } else if (diff <= -12) {
                v.reasons.add(new Reason("trend_down", GREEN, -diff));
            }
        }

        v.level = worst;
        if (v.used == 0) {
            v.steps.add("take_first_scan");
            for (String t : TYPES) v.missing.add(t);
            return v;
        }

        for (String t : TYPES) {
            boolean found = false;
            for (Item it : latest) if (it.type.equals(t)) found = true;
            if (!found) v.missing.add(t);
        }

        // general steps by overall level
        if (v.emergency) {
            v.steps.add("call_now");
        }
        switch (worst) {
            case RED:
                v.steps.add("see_doctor");
                v.steps.add("emergency_if_severe");
                break;
            case AMBER:
                v.steps.add("rest_retake");
                v.steps.addAll(steps);
                v.steps.add("doctor_if_persist");
                break;
            default:
                v.steps.addAll(steps);
                v.steps.add("keep_routine");
                break;
        }
        if (worst.equals(RED)) v.steps.addAll(steps);
        if (!v.missing.isEmpty() && !worst.equals(RED)) v.steps.add("scan_more");

        double coverage = v.used / 4.0;
        v.confidence = (int) Math.round(qualitySum / (double) v.used * (0.5 + 0.5 * coverage));
        return v;
    }

    private static void heart(Item it, Verdict v, Set<String> steps) {
        int bpm = (int) Math.round(it.value);
        if (it.chestPain) {
            v.reasons.add(new Reason("chest_pain", RED, bpm));
        }
        switch (it.level) {
            case GREEN: v.reasons.add(new Reason("heart_ok", GREEN, bpm)); break;
            case AMBER:
                v.reasons.add(new Reason(bpm > 100 ? "heart_high" : "heart_low", AMBER, bpm));
                break;
            case RED:
                v.reasons.add(new Reason(bpm > 120 ? "heart_very_high" : "heart_very_low", RED, bpm));
                break;
            default: break;
        }
    }

    private static void cough(Item it, Verdict v, Set<String> steps) {
        int n = (int) Math.round(it.value);
        switch (it.level) {
            case GREEN: v.reasons.add(new Reason("cough_ok", GREEN, n)); break;
            case AMBER:
                v.reasons.add(new Reason("cough_many", AMBER, n));
                steps.add("cough_two_weeks");
                break;
            case RED:
                v.reasons.add(new Reason("cough_severe", RED, n));
                steps.add("cough_two_weeks");
                break;
            default: break;
        }
    }

    private static void eyelid(Item it, Verdict v, Set<String> steps) {
        int pct = (int) Math.round(it.value * 100);
        if (AMBER.equals(it.level) || RED.equals(it.level)) {
            v.reasons.add(new Reason("eyelid_pale", AMBER, pct));
            steps.add("eyelid_daylight");
        } else if (GREEN.equals(it.level)) {
            v.reasons.add(new Reason("eyelid_ok", GREEN, pct));
        }
    }

    private static void voice(Item it, Verdict v, Set<String> steps) {
        int pct = (int) Math.round(it.value * 100);
        if (AMBER.equals(it.level) || RED.equals(it.level)) {
            v.reasons.add(new Reason("voice_rough", AMBER, pct));
            steps.add("voice_rest");
        } else if (GREEN.equals(it.level)) {
            v.reasons.add(new Reason("voice_ok", GREEN, pct));
        }
    }

    /** The more serious of two levels. */
    public static String worse(String a, String b) {
        return rank(b) > rank(a) ? b : a;
    }

    private static int rank(String l) {
        if (RED.equals(l)) return 3;
        if (AMBER.equals(l)) return 2;
        if (GREEN.equals(l)) return 1;
        return 0;
    }
}
