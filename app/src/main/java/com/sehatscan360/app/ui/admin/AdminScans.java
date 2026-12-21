package com.sehatscan360.app.ui.admin;

import com.sehatscan360.app.ml.SnapshotEngine;
import com.sehatscan360.app.util.Thresholds;

import java.util.HashMap;
import java.util.Map;

/** Rules used when an admin types a scan in by hand (same cut-offs as the live scans). */
final class AdminScans {
    private AdminScans() {}

    static String level(String type, double value, Thresholds t) {
        switch (type) {
            case "heart": return SnapshotEngine.levelForBpm((int) Math.round(value), t);
            case "cough": return value >= 10 ? "red" : value >= 6 ? "amber" : "green";
            case "eyelid": return value >= 42 ? "green" : "amber";   // red share in percent
            case "voice": return value >= 80 ? "green" : "amber";    // clarity in percent
            default: return "none";
        }
    }

    static Map<String, Object> metrics(String type, double value) {
        Map<String, Object> m = new HashMap<>();
        switch (type) {
            case "heart": m.put("bpm", (long) Math.round(value)); m.put("resting", true); break;
            case "cough": m.put("count", (long) Math.round(value)); break;
            case "eyelid": m.put("redShare", value / 100.0); break;
            case "voice": m.put("clarity", value / 100.0); break;
            default: break;
        }
        return m;
    }

    static String summary(String type, Map<?, ?> m) {
        if (m == null) return "";
        Object v;
        switch (type == null ? "" : type) {
            case "heart": v = m.get("bpm"); return v == null ? "" : v + " bpm";
            case "cough": v = m.get("count"); return v == null ? "" : v + " coughs";
            case "eyelid":
                if (m.get("pAnemic") instanceof Number)
                    return "risk " + Math.round(((Number) m.get("pAnemic")).doubleValue() * 100) + "%";
                v = m.get("redShare");
                return v instanceof Number ? Math.round(((Number) v).doubleValue() * 100) + "% red" : "";
            case "voice":
                v = m.get("clarity");
                return v instanceof Number ? Math.round(((Number) v).doubleValue() * 100) + "% clarity" : "";
            default: return "";
        }
    }
}
