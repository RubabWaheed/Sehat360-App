package com.sehatscan360.app.ml;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A simple 0-100 "wellness score" for motivation only: recent scan results (70%), today's water (10%) and the check-in streak (20%).
 * It is not a medical measurement. Pure Java.
 */
public final class HealthScore {
    public static final class Entry {
        public final String type, level;
        public final int ageDays;

        public Entry(String type, String level, int ageDays) {
            this.type = type;
            this.level = level;
            this.ageDays = ageDays;
        }
    }

    private HealthScore() {}

    private static int points(String level) {
        if ("green".equals(level)) return 100;
        if ("amber".equals(level)) return 60;
        if ("red".equals(level)) return 25;
        return -1; // none / unknown
    }

    /** @return 0..100, or -1 when there is no usable scan from the last 14 days */
    public static int compute(List<Entry> scans, double waterRatio, int streakDays) {
        Map<String, Entry> latest = new HashMap<>(); // newest scan per type; list may be in any order
        for (Entry e : scans) {
            if (e.ageDays > 14 || points(e.level) < 0 || "weight".equals(e.type)) continue;
            Entry old = latest.get(e.type);
            if (old == null || e.ageDays < old.ageDays) latest.put(e.type, e);
        }
        if (latest.isEmpty()) return -1;
        double sum = 0;
        for (Entry e : latest.values()) sum += points(e.level);
        double scanPart = sum / latest.size();
        double water = Math.max(0, Math.min(1, waterRatio)) * 100;
        double streak = Math.min(Math.max(streakDays, 0), 7) / 7.0 * 100;
        return (int) Math.round(scanPart * 0.7 + water * 0.1 + streak * 0.2);
    }

    public static String band(int score) {
        if (score < 0) return "none";
        if (score >= 80) return "great";
        if (score >= 60) return "ok";
        return "low";
    }
}
