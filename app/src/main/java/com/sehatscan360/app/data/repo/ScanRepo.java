package com.sehatscan360.app.data.repo;

import android.content.Context;

import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanDao;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.sync.SyncWorker;
import com.sehatscan360.app.util.Session;

/**
 * Write path of the offline-first design: write to Room first (PENDING), then ask
 * WorkManager to push to Firestore when internet is available.
 */
public final class ScanRepo {
    private ScanRepo() {}

    public static void save(Context c, ScanEntity s) {
        Context app = c.getApplicationContext();
        AppDatabase.IO.execute(() -> {
            long now = System.currentTimeMillis();
            if (s.createdAt == 0) s.createdAt = now;
            s.updatedAt = now;
            s.syncState = "PENDING";
            AppDatabase.get(app).scanDao().upsert(s);
            if (Session.isSignedIn()) SyncWorker.enqueue(app);
            else com.sehatscan360.app.data.remote.GuestStats.scan(s.type);
        });
    }

    /** Builds a new scan row and saves it. Used by the cough, eyelid and voice scans. */
    public static void saveNew(Context c, String type, org.json.JSONObject metrics, String level,
                               int quality, String note) {
        ScanEntity s = new ScanEntity();
        s.id = java.util.UUID.randomUUID().toString();
        s.ownerUid = Session.uid();
        s.type = type;
        s.createdAt = System.currentTimeMillis();
        s.quality = quality;
        s.level = level;
        s.note = note == null ? "" : note;
        s.metricsJson = metrics.toString();
        s.waveformJson = "[]";
        save(c, s);
    }

    public static void updateNote(Context c, String id, String note) {
        Context app = c.getApplicationContext();
        AppDatabase.IO.execute(() -> {
            ScanDao dao = AppDatabase.get(app).scanDao();
            ScanEntity s = dao.get(id);
            if (s == null) return;
            s.note = note;
            s.updatedAt = System.currentTimeMillis();
            s.syncState = "PENDING";
            dao.upsert(s);
            if (Session.isSignedIn()) SyncWorker.enqueue(app);
        });
    }

    /** Soft delete: hidden at once, removed from Firestore by the sync worker. */
    public static void softDelete(Context c, String id) {
        Context app = c.getApplicationContext();
        AppDatabase.IO.execute(() -> {
            ScanDao dao = AppDatabase.get(app).scanDao();
            ScanEntity s = dao.get(id);
            if (s == null) return;
            if (!Session.isSignedIn()) { // guest: nothing to sync, just remove
                dao.purge(id);
                return;
            }
            s.deletedAt = System.currentTimeMillis();
            s.updatedAt = s.deletedAt;
            s.syncState = "PENDING";
            dao.upsert(s);
            SyncWorker.enqueue(app);
        });
    }

    /** Undo for a delete. Guest deletes are final, so the full row is passed back in. */
    public static void restore(Context c, ScanEntity original) {
        Context app = c.getApplicationContext();
        AppDatabase.IO.execute(() -> {
            original.deletedAt = 0;
            original.updatedAt = System.currentTimeMillis();
            original.syncState = "PENDING";
            AppDatabase.get(app).scanDao().upsert(original);
            if (Session.isSignedIn()) SyncWorker.enqueue(app);
        });
    }
}
