package com.sehatscan360.app.data.remote;

import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Anonymous guest counters for the admin: guestStats/{yyyy-MM-dd} holds how many guest sessions and
 * scans of each type happened that day. No personal data and no scan content is ever sent for guests;
 * the scans themselves are erased from the phone when the app restarts.
 */
public final class GuestStats {
    private GuestStats() {}

    public static void scan(String type) { inc(type); }

    public static void session() { inc("sessions"); }

    private static void inc(String field) {
        try {
            String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            Map<String, Object> m = new HashMap<>();
            m.put("date", day);
            m.put(field, FieldValue.increment(1));
            FirebaseFirestore.getInstance().collection("guestStats").document(day)
                    .set(m, SetOptions.merge()); // queued by Firestore when offline
        } catch (Exception ignored) {
        }
    }
}
