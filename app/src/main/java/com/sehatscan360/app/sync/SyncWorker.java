package com.sehatscan360.app.sync;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanDao;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.util.Prefs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Pushes PENDING scans to Firestore (users/{uid}/scans), then pulls remote changes.
 * Runs only when the network is connected. Latest updatedAt wins. A user delete is a flag, never
 * a real delete, so the data stays available to the admin.
 */
public class SyncWorker extends Worker {

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static void enqueue(Context c) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build();
        OneTimeWorkRequest req = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(c.getApplicationContext())
                .enqueueUniqueWork("sync", ExistingWorkPolicy.APPEND_OR_REPLACE, req);
    }

    public static void cancel(Context c) {
        WorkManager.getInstance(c.getApplicationContext()).cancelUniqueWork("sync");
    }

    private static <T> T await(Task<T> t) throws Exception {
        return Tasks.await(t, 30, TimeUnit.SECONDS);
    }

    @NonNull
    @Override
    public Result doWork() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return Result.success();
        String uid = user.getUid();
        ScanDao dao = AppDatabase.get(getApplicationContext()).scanDao();
        CollectionReference col = FirebaseFirestore.getInstance()
                .collection("users").document(uid).collection("scans");
        int bad = 0;
        String lastError = "";
        try {
            for (ScanEntity s : dao.pending(uid)) {
                DocumentReference ref = col.document(s.id);
                try {
                    // A delete by the user is only a flag (deletedByUser): the admin keeps the data.
                    await(ref.set(toMap(s)));
                    ScanEntity cur = dao.get(s.id);
                    if (cur != null && cur.updatedAt == s.updatedAt) {
                        cur.syncState = "SYNCED";
                        dao.upsert(cur);
                    }
                } catch (Exception e) {
                    if (isDenied(e)) {
                        // The rules refused this change (for example an undo after the allowed time).
                        // Take the server's version on the pull below.
                        ScanEntity cur = dao.get(s.id);
                        if (cur != null) {
                            cur.syncState = "SYNCED";
                            cur.updatedAt = 0;
                            dao.upsert(cur);
                        }
                    } else if (isNetwork(e)) {
                        throw e;
                    } else {
                        // a problem with this one scan must never block the others
                        bad++;
                        lastError = String.valueOf(e.getMessage());
                    }
                }
            }
            pull(dao, col, uid);
            Prefs.setLastSync(getApplicationContext(), System.currentTimeMillis());
            Prefs.put(getApplicationContext(), "syncErr", bad == 0 ? "" : bad + " scan(s) could not be uploaded: " + lastError);
            return Result.success();
        } catch (Exception e) {
            Prefs.put(getApplicationContext(), "syncErr", String.valueOf(e.getMessage()));
            if (isDenied(e)) return Result.failure(); // never retry a permission error
            return getRunAttemptCount() >= 8 ? Result.failure() : Result.retry();
        }
    }

    private static boolean isNetwork(Exception e) {
        Throwable t = (e instanceof ExecutionException && e.getCause() != null) ? e.getCause() : e;
        if (t instanceof java.util.concurrent.TimeoutException || t instanceof java.io.IOException) return true;
        if (t instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code c = ((FirebaseFirestoreException) t).getCode();
            return c == FirebaseFirestoreException.Code.UNAVAILABLE || c == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED;
        }
        return false;
    }

    /** Converts org.json values into types Firestore accepts (no JSONArray, JSONObject or JSONObject.NULL). */
    static Object safe(Object v, boolean insideList) {
        if (v == null || v == JSONObject.NULL) return null;
        if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            Map<String, Object> m = new HashMap<>();
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                m.put(k, safe(o.opt(k), false));
            }
            return m;
        }
        if (v instanceof JSONArray) {
            JSONArray a = (JSONArray) v;
            if (insideList) return a.toString(); // Firestore has no lists inside lists
            List<Object> l = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) l.add(safe(a.opt(i), true));
            return l;
        }
        if (v instanceof Double && (((Double) v).isNaN() || ((Double) v).isInfinite())) return null;
        if (v instanceof Number || v instanceof Boolean || v instanceof String) return v;
        return String.valueOf(v);
    }

    private static boolean isDenied(Exception e) {
        Throwable t = (e instanceof ExecutionException && e.getCause() != null) ? e.getCause() : e;
        return t instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) t).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
    }

    private void pull(ScanDao dao, CollectionReference col, String uid) throws Exception {
        QuerySnapshot qs = await(col.get(Source.SERVER));
        Set<String> remoteIds = new HashSet<>();
        for (DocumentSnapshot d : qs.getDocuments()) {
            remoteIds.add(d.getId());
            ScanEntity local = dao.get(d.getId());
            long remoteUpdated = millis(d.getTimestamp("updatedAt"));
            if (local == null) {
                dao.upsert(fromDoc(d, uid));
            } else if ("SYNCED".equals(local.syncState) && remoteUpdated > local.updatedAt) {
                dao.upsert(fromDoc(d, uid));
            }
        }
        // a SYNCED scan missing on the server was deleted elsewhere (for example by the admin)
        for (ScanEntity l : dao.allSynced(uid)) {
            if (!remoteIds.contains(l.id)) dao.purge(l.id);
        }
    }

    private static long millis(Timestamp t) { return t == null ? 0L : t.toDate().getTime(); }

    private static Map<String, Object> toMap(ScanEntity s) throws Exception {
        Map<String, Object> m = new HashMap<>();
        m.put("personId", s.personId);
        m.put("type", s.type);
        m.put("createdAt", new Timestamp(new Date(s.createdAt)));
        m.put("updatedAt", new Timestamp(new Date(s.updatedAt)));
        m.put("quality", s.quality);
        m.put("level", s.level);
        m.put("note", s.note == null ? "" : s.note);
        m.put("modelVersion", "signal-v1");
        boolean gone = s.deletedAt > 0;
        m.put("deletedByUser", gone);
        if (gone) m.put("deletedAt", FieldValue.serverTimestamp());
        Map<String, Object> metrics = new HashMap<>();
        if (s.metricsJson != null) {
            JSONObject o = new JSONObject(s.metricsJson);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                metrics.put(k, safe(o.opt(k), false));
            }
        }
        m.put("metrics", metrics);
        List<Object> wave = new ArrayList<>();
        if (s.waveformJson != null) {
            JSONArray a = new JSONArray(s.waveformJson);
            for (int i = 0; i < a.length(); i++) {
                double d = a.optDouble(i, 0);
                wave.add(Double.isNaN(d) || Double.isInfinite(d) ? 0.0 : d);
            }
        }
        m.put("waveform", wave);
        return m;
    }

    @SuppressWarnings("unchecked")
    private static ScanEntity fromDoc(DocumentSnapshot d, String uid) {
        ScanEntity s = new ScanEntity();
        s.id = d.getId();
        s.ownerUid = uid;
        s.personId = d.getString("personId");
        s.type = d.getString("type");
        s.createdAt = millis(d.getTimestamp("createdAt"));
        s.updatedAt = millis(d.getTimestamp("updatedAt"));
        Long q = d.getLong("quality");
        s.quality = q == null ? 0 : q.intValue();
        s.level = d.getString("level");
        s.note = d.getString("note");
        Object metrics = d.get("metrics");
        s.metricsJson = metrics instanceof Map ? new JSONObject((Map<String, Object>) metrics).toString() : "{}";
        Object wave = d.get("waveform");
        s.waveformJson = wave instanceof List ? new JSONArray((List<Object>) wave).toString() : "[]";
        s.syncState = "SYNCED";
        // a scan the user deleted stays hidden on the phone until the admin approves a restore
        if (Boolean.TRUE.equals(d.getBoolean("deletedByUser"))) {
            long t = millis(d.getTimestamp("deletedAt"));
            s.deletedAt = t > 0 ? t : 1;
        } else {
            s.deletedAt = 0;
        }
        return s;
    }
}
