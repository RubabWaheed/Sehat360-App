package com.sehatscan360.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.sync.SyncWorker;
import com.sehatscan360.app.ui.auth.LoginActivity;
import com.sehatscan360.app.ui.home.HomeFragment;
import com.sehatscan360.app.ui.profile.ProfileFragment;
import com.sehatscan360.app.ui.assistant.AssistantFragment;
import com.sehatscan360.app.ui.scan.ScanFragment;
import com.sehatscan360.app.util.Prefs;

import java.util.HashMap;
import java.util.Map;

/** Home, Scan (centre button), History and Profile. */
public class MainActivity extends AppCompatActivity {
    private ListenerRegistration profileListener;
    private boolean leaving;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment f = id == R.id.nav_scan ? new ScanFragment()
                    : id == R.id.nav_ai ? new AssistantFragment()
                    : id == R.id.nav_care ? new com.sehatscan360.app.ui.care.CareFragment()
                    : id == R.id.nav_profile ? new ProfileFragment() : new HomeFragment();
            getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                    .replace(R.id.container, f).commit();
            return true;
        });
        if (savedInstanceState == null) nav.setSelectedItemId(R.id.nav_home);

        if (!Prefs.consentAccepted(this)) showConsent();

        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u != null) {
            SyncWorker.enqueue(this); // push anything saved while offline
            watchProfile(u);
        }
    }

    /** S08: the "screening only" disclaimer must be accepted and cannot be skipped. */
    private void showConsent() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.consent_title)
                .setMessage(R.string.consent_body)
                .setCancelable(false)
                .setPositiveButton(R.string.accept, (d, w) -> {
                    Prefs.setConsentAccepted(this);
                    FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
                    if (u != null) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("version", Prefs.DISCLAIMER_VERSION);
                        m.put("acceptedAt", FieldValue.serverTimestamp());
                        FirebaseFirestore.getInstance().collection("users").document(u.getUid())
                                .collection("consents").add(m);
                    }
                })
                .setNegativeButton(R.string.exit, (d, w) -> finishAffinity())
                .show();
    }

    /** Watches users/{uid}: if the admin deletes or disables the account, the session is closed. */
    private void watchProfile(@NonNull FirebaseUser u) {
        profileListener = FirebaseFirestore.getInstance().collection("users").document(u.getUid())
                .addSnapshotListener((snap, e) -> {
                    if (e != null || snap == null || leaving) return;
                    if (!snap.exists()) {
                        if (!snap.getMetadata().isFromCache()) accountRemoved(u);
                        return;
                    }
                    if ("disabled".equals(snap.getString("status"))) {
                        leaving = true;
                        Toast.makeText(this, R.string.err_disabled, Toast.LENGTH_LONG).show();
                        logoutToLogin();
                    }
                });
    }

    private void accountRemoved(FirebaseUser u) {
        leaving = true;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.account_removed_title)
                .setMessage(R.string.account_removed_msg)
                .setCancelable(false)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    String uid = u.getUid();
                    AppDatabase.IO.execute(() -> AppDatabase.get(getApplicationContext())
                            .scanDao().purgeOwner(uid));
                    u.delete().addOnCompleteListener(t -> logoutToLogin());
                })
                .show();
    }

    private void logoutToLogin() {
        SyncWorker.cancel(this);
        FirebaseAuth.getInstance().signOut();
        Prefs.clearSession(this);
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
    }

    @Override
    protected void onDestroy() {
        if (profileListener != null) profileListener.remove();
        super.onDestroy();
    }
}
