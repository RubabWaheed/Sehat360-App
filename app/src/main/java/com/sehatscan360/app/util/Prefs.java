package com.sehatscan360.app.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/** Small key-value store for settings and cached profile values. */
public final class Prefs {
    public static final String DISCLAIMER_VERSION = "1";

    private Prefs() {}

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("sehat_prefs", Context.MODE_PRIVATE);
    }

    /** 0 = follow system, 1 = light, 2 = dark */
    public static int themeMode(Context c) { return p(c).getInt("theme", 0); }

    public static void setThemeMode(Context c, int mode) { p(c).edit().putInt("theme", mode).apply(); }

    public static int nightMode(Context c) {
        switch (themeMode(c)) {
            case 1: return AppCompatDelegate.MODE_NIGHT_NO;
            case 2: return AppCompatDelegate.MODE_NIGHT_YES;
            default: return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }
    }

    public static String str(Context c, String key) { return p(c).getString(key, ""); }

    public static void put(Context c, String key, String value) { p(c).edit().putString(key, value).apply(); }

    public static long lng(Context c, String key) { return p(c).getLong(key, 0L); }

    public static void put(Context c, String key, long value) { p(c).edit().putLong(key, value).apply(); }

    public static boolean isGuest(Context c) { return p(c).getBoolean("guest", false); }

    public static void setGuest(Context c, boolean g) { p(c).edit().putBoolean("guest", g).apply(); }

    public static boolean onboarded(Context c) { return p(c).getBoolean("onboarded", false); }

    public static void setOnboarded(Context c) { p(c).edit().putBoolean("onboarded", true).apply(); }

    public static boolean expCough(Context c) { return p(c).getBoolean("exp_cough", false); }

    public static void setExpCough(Context c, boolean on) { p(c).edit().putBoolean("exp_cough", on).apply(); }

    public static boolean reminderOn(Context c) { return p(c).getBoolean("reminder", false); }

    public static void setReminderOn(Context c, boolean on) { p(c).edit().putBoolean("reminder", on).apply(); }

    public static long lastSync(Context c) { return lng(c, "lastSync"); }

    public static void setLastSync(Context c, long t) { put(c, "lastSync", t); }

    public static boolean consentAccepted(Context c) {
        return DISCLAIMER_VERSION.equals(str(c, "consentVersion"));
    }

    public static void setConsentAccepted(Context c) { put(c, "consentVersion", DISCLAIMER_VERSION); }

    /** Forget the cached profile when the user logs out (local scans stay in Room). */
    public static void clearSession(Context c) {
        p(c).edit().remove("name").remove("username").remove("email").remove("role")
                .remove("memberSince").remove("guest").apply();
    }

    // ----- water tracker (per phone, per day)
    private static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
    }

    public static int waterGoal(Context c) { return p(c).getInt("water_goal", 8); }

    public static void setWaterGoal(Context c, int glasses) {
        p(c).edit().putInt("water_goal", Math.max(1, Math.min(20, glasses))).apply();
    }

    /** Glasses drunk on the given day (yyyy-MM-dd). */
    public static int water(Context c, String day) { return p(c).getInt("water_" + day, 0); }

    public static int waterToday(Context c) { return water(c, today()); }

    public static void setWaterToday(Context c, int glasses) {
        p(c).edit().putInt("water_" + today(), Math.max(0, Math.min(40, glasses))).apply();
    }

    // ----- assistant settings
    /** 0 auto, 1 English, 2 Roman Urdu, 3 Urdu */
    public static int aiLang(Context c) { return p(c).getInt("ai_lang", 0); }

    public static void setAiLang(Context c, int l) { p(c).edit().putInt("ai_lang", l).apply(); }

    public static String aiKey(Context c) { return p(c).getString("ai_key", ""); }

    public static void setAiKey(Context c, String k) { p(c).edit().putString("ai_key", k == null ? "" : k.trim()).apply(); }

    public static String aiModel(Context c) { return p(c).getString("ai_model", ""); }

    public static void setAiModel(Context c, String m) { p(c).edit().putString("ai_model", m == null ? "" : m.trim()).apply(); }

    public static boolean aiShare(Context c) { return p(c).getBoolean("ai_share", false); }

    public static void setAiShare(Context c, boolean on) { p(c).edit().putBoolean("ai_share", on).apply(); }
}
