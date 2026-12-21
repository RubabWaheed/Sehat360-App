package com.sehatscan360.app.ui.achievements;

import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.ui.home.HomeFragment;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Badges worked out from the saved scans. Nothing is stored; they are recomputed each time. */
public final class Achievements {
    private Achievements() {}

    public static final class Badge {
        public final int titleRes, descRes;
        public final int have, need;
        Badge(int t, int d, int have, int need) {
            titleRes = t; descRes = d; this.have = Math.min(have, need); this.need = need;
        }
        public boolean unlocked() { return have >= need; }
    }

    public static List<Badge> compute(List<ScanEntity> scans) {
        int total = scans == null ? 0 : scans.size();
        int heart = 0, greenRestingHeart = 0;
        Set<String> types = new HashSet<>();
        if (scans != null) {
            for (ScanEntity s : scans) {
                types.add(s.type);
                if ("heart".equals(s.type)) {
                    heart++;
                    if ("green".equals(s.level) && resting(s.metricsJson)) greenRestingHeart++;
                }
            }
        }
        int streak = HomeFragment.streak(scans);
        int kinds = 0;
        for (String t : new String[]{"heart", "cough", "eyelid", "voice"}) if (types.contains(t)) kinds++;
        List<Badge> out = new ArrayList<>();
        out.add(new Badge(R.string.aw_first_t, R.string.aw_first_d, total, 1));
        out.add(new Badge(R.string.aw_ten_t, R.string.aw_ten_d, total, 10));
        out.add(new Badge(R.string.aw_twentyfive_t, R.string.aw_twentyfive_d, total, 25));
        out.add(new Badge(R.string.aw_all_t, R.string.aw_all_d, kinds, 4));
        out.add(new Badge(R.string.aw_streak3_t, R.string.aw_streak3_d, streak, 3));
        out.add(new Badge(R.string.aw_streak7_t, R.string.aw_streak7_d, streak, 7));
        out.add(new Badge(R.string.aw_heart5_t, R.string.aw_heart5_d, heart, 5));
        out.add(new Badge(R.string.aw_green_t, R.string.aw_green_d, greenRestingHeart, 3));
        return out;
    }

    public static int unlockedCount(List<Badge> badges) {
        int n = 0;
        for (Badge b : badges) if (b.unlocked()) n++;
        return n;
    }

    private static boolean resting(String json) {
        try {
            return new JSONObject(json).optBoolean("resting", true);
        } catch (Exception e) {
            return true;
        }
    }
}
