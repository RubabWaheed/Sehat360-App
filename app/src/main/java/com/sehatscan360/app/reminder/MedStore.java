package com.sehatscan360.app.reminder;

import android.content.Context;

import com.sehatscan360.app.util.Prefs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Medicine reminders (name + time of day) kept in preferences as JSON. Stays on this phone. */
public final class MedStore {
    public static final class Med {
        public final int id, hour, minute;
        /** 1 = every day, 2 = every second day, ... */
        public final int interval;
        /** Epoch day of the first dose. */
        public final long start;
        /** Course length in days, 0 = until deleted. */
        public final int course;
        /** One-time reminder (for example a follow-up): removed after it rings. */
        public final boolean once;
        public final String name;

        public Med(int id, String name, int hour, int minute, int interval, long start, int course, boolean once) {
            this.id = id;
            this.name = name;
            this.hour = hour;
            this.minute = minute;
            this.interval = Math.max(1, interval);
            this.start = start;
            this.course = Math.max(0, course);
            this.once = once;
        }

        public String time() { return String.format(java.util.Locale.US, "%02d:%02d", hour, minute); }
    }

    private MedStore() {}

    public static List<Med> all(Context c) {
        List<Med> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(Prefs.str(c, "meds").isEmpty() ? "[]" : Prefs.str(c, "meds"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Med(o.getInt("id"), o.getString("name"), o.getInt("h"), o.getInt("m"),
                        o.optInt("i", 1), o.optLong("s", java.time.LocalDate.now().toEpochDay()),
                        o.optInt("c", 0), o.optBoolean("o", false)));
            }
        } catch (Exception ignored) { /* corrupt data: start empty */ }
        return out;
    }

    private static void save(Context c, List<Med> l) {
        JSONArray a = new JSONArray();
        try {
            for (Med m : l) a.put(new JSONObject().put("id", m.id).put("name", m.name).put("h", m.hour).put("m", m.minute)
                    .put("i", m.interval).put("s", m.start).put("c", m.course).put("o", m.once));
        } catch (Exception ignored) { }
        Prefs.put(c, "meds", a.toString());
    }

    /** Reminder that starts {@code startInDays} days from today (0 = today). */
    public static Med add(Context c, String name, int hour, int minute, int interval, int startInDays,
                          int course, boolean once) {
        List<Med> l = all(c);
        int id = 1;
        for (Med m : l) id = Math.max(id, m.id + 1);
        Med med = new Med(id, name.trim(), hour, minute, interval,
                java.time.LocalDate.now().toEpochDay() + Math.max(0, startInDays), course, once);
        l.add(med);
        save(c, l);
        MedAlarm.schedule(c, med);
        return med;
    }

    public static void remove(Context c, int id) {
        List<Med> l = all(c);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id == id) l.remove(i);
        save(c, l);
        MedAlarm.cancel(c, id);
    }

    public static Med find(Context c, int id) {
        for (Med m : all(c)) if (m.id == id) return m;
        return null;
    }
}
