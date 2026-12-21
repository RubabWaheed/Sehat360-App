package com.sehatscan360.app;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.PersistentCacheSettings;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.util.Prefs;

/** Application class: Firestore offline cache, saved theme, and clearing temporary guest data. */
public class SehatApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(Prefs.nightMode(this));
        // Guest mode is temporary: whatever a guest did is erased the next time the app starts.
        Prefs.setGuest(this, false);
        AppDatabase.IO.execute(() -> AppDatabase.get(getApplicationContext()).scanDao().purgeGuest());
        watchBackground();
        AppDatabase.IO.execute(() -> com.sehatscan360.app.reminder.MedAlarm.rescheduleAll(getApplicationContext()));
        if (FirebaseApp.getApps(this).isEmpty()) return; // google-services.json missing: Splash explains
        FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder()
                        .setSizeBytes(100L * 1024 * 1024).build())
                .build();
        FirebaseFirestore.getInstance().setFirestoreSettings(settings);
    }

    private static final long GUEST_GRACE_MS = 20_000;
    private int started;
    private long backgroundAt;

    /**
     * Guest data must not survive "closing" the app. Android often keeps the process alive, so besides
     * the purge at process start we also purge when a guest comes back after being away more than 20 s.
     */
    private void watchBackground() {
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityStarted(Activity a) {
                applyInsets(a);
                if (started == 0 && backgroundAt > 0
                        && SystemClock.elapsedRealtime() - backgroundAt > GUEST_GRACE_MS
                        && !FirebaseApp.getApps(SehatApp.this).isEmpty()
                        && !com.sehatscan360.app.util.Session.isSignedIn()) {
                    AppDatabase.IO.execute(() -> AppDatabase.get(getApplicationContext()).scanDao().purgeGuest());
                }
                started++;
            }
            @Override public void onActivityStopped(Activity a) {
                started = Math.max(0, started - 1);
                if (started == 0 && !a.isChangingConfigurations()) backgroundAt = SystemClock.elapsedRealtime();
            }
            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }

    /**
     * From Android 15 every app draws edge to edge, so screens would slide under the status bar and the
     * navigation bar. Pad the content area by the system bars (and the keyboard) once per screen.
     */
    private static void applyInsets(Activity a) {
        View content = a.findViewById(android.R.id.content);
        if (content == null || content.getTag(R.id.tag_insets) != null) return;
        content.setTag(R.id.tag_insets, Boolean.TRUE);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            androidx.core.graphics.Insets b = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars()
                            | androidx.core.view.WindowInsetsCompat.Type.displayCutout()
                            | androidx.core.view.WindowInsetsCompat.Type.ime());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return androidx.core.view.WindowInsetsCompat.CONSUMED;
        });
        androidx.core.view.ViewCompat.requestApplyInsets(content);
    }
}
