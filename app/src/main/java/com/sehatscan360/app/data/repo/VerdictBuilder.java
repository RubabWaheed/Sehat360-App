package com.sehatscan360.app.data.repo;

import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.ml.VerdictEngine;
import com.sehatscan360.app.util.Thresholds;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Turns the saved scans into the input of the VerdictEngine (newest good scan of each type, last 24 h). */
public final class VerdictBuilder {
    public static final class Built {
        public VerdictEngine.Verdict verdict;
        public final Map<String, ScanEntity> latest = new LinkedHashMap<>();
    }

    private VerdictBuilder() {}

    /** @param newestFirst the user's visible scans, newest first */
    public static Built build(List<ScanEntity> newestFirst, Thresholds th) {
        long now = System.currentTimeMillis();
        long dayAgo = now - 24L * 3600 * 1000, weekAgo = now - 7L * 24 * 3600 * 1000;
        Built b = new Built();
        List<VerdictEngine.Item> items = new ArrayList<>();
        List<Double> hearts = new ArrayList<>();
        if (newestFirst != null) {
            for (ScanEntity s : newestFirst) {
                if (!isHealthScan(s.type)) continue;   // quick tests (reaction, vision...) do not feed the verdict
                boolean chest = chestPain(s);
                if (!chest && (s.quality < th.minQuality || "none".equals(s.level))) continue;
                if ("heart".equals(s.type) && s.createdAt >= weekAgo && hearts.size() < 8
                        && !"none".equals(s.level) && s.quality >= th.minQuality) {
                    hearts.add((double) value(s));
                }
                if (s.createdAt < dayAgo || b.latest.containsKey(s.type)) continue;
                b.latest.put(s.type, s);
                items.add(new VerdictEngine.Item(s.type, s.level == null ? "none" : s.level,
                        s.quality, value(s), chest));
            }
        }
        Collections.reverse(hearts); // oldest first
        double[] arr = new double[hearts.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = hearts.get(i);
        b.verdict = VerdictEngine.evaluate(items, arr);
        return b;
    }

    private static boolean isHealthScan(String type) {
        return "heart".equals(type) || "cough".equals(type) || "eyelid".equals(type) || "voice".equals(type);
    }

    private static boolean chestPain(ScanEntity s) {
        try {
            return "heart".equals(s.type) && new JSONObject(s.metricsJson).optBoolean("chestPain", false);
        } catch (Exception e) {
            return false;
        }
    }

    private static double value(ScanEntity s) {
        try {
            JSONObject m = new JSONObject(s.metricsJson);
            switch (s.type) {
                case "heart": return m.optDouble("bpm", 0);
                case "cough": return m.optDouble("count", 0);
                case "eyelid": return m.optDouble("redShare", 0);
                case "voice": return m.optDouble("clarity", 0);
                default: return 0;
            }
        } catch (Exception e) {
            return 0;
        }
    }
}
