package com.sehatscan360.app.ml;

import com.sehatscan360.app.R;
import com.sehatscan360.app.util.Thresholds;

/** Colour rules for the Health Snapshot (section 10.5). Heart-rate rules only in this release. */
public final class SnapshotEngine {
    public static final String GREEN = "green", AMBER = "amber", RED = "red", NONE = "none";

    private SnapshotEngine() {}

    /** The more serious of two levels: red > amber > green > none. */
    public static String worst(String a, String b) {
        return rank(b) > rank(a) ? b : a;
    }

    private static int rank(String l) {
        if (RED.equals(l)) return 3;
        if (AMBER.equals(l)) return 2;
        if (GREEN.equals(l)) return 1;
        return 0;
    }

    /** Resting heart-rate level. Green 60-100, Amber 50-59 or 101-120, Red below 50 or above 120. */
    public static String levelForBpm(int bpm, Thresholds t) {
        if (bpm >= t.hrGreenMin && bpm <= t.hrGreenMax) return GREEN;
        if (bpm < t.hrAmberMin || bpm > t.hrAmberMax) return RED;
        return AMBER;
    }

    public static int heartLabelRes(int bpm, boolean resting) {
        if (!resting) return R.string.label_not_resting;
        if (bpm < 60) return R.string.label_low;
        if (bpm <= 100) return R.string.label_normal;
        return R.string.label_high;
    }

    public static int statusWordRes(String level) {
        switch (level == null ? NONE : level) {
            case GREEN: return R.string.status_green;
            case AMBER: return R.string.status_amber;
            case RED: return R.string.status_red;
            default: return R.string.status_none;
        }
    }

    /** Short sentence for the Home snapshot, which can combine several scans. */
    public static int snapshotTextRes(String level) {
        switch (level == null ? NONE : level) {
            case GREEN: return R.string.snap_green;
            case AMBER: return R.string.snap_amber;
            case RED: return R.string.snap_red;
            default: return R.string.insight_none;
        }
    }

    public static int insightRes(String level) {
        switch (level == null ? NONE : level) {
            case GREEN: return R.string.insight_green;
            case AMBER: return R.string.insight_amber;
            case RED: return R.string.insight_red;
            default: return R.string.insight_none;
        }
    }
}
