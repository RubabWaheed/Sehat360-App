package com.sehatscan360.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.MainActivity;
import com.sehatscan360.app.ui.admin.AdminActivity;
import com.sehatscan360.app.util.Prefs;

/** Decides where to go: login, home or admin portal. Works offline (uses the Firestore cache). */
public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        if (FirebaseApp.getApps(this).isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.firebase_missing_title)
                    .setMessage(R.string.firebase_missing_msg)
                    .setCancelable(false)
                    .setPositiveButton(R.string.ok, (d, w) -> finish())
                    .show();
            return;
        }
        new Handler(Looper.getMainLooper()).postDelayed(this::route, 900);
    }

    private void route() {
        if (!Prefs.onboarded(this)) {
            startActivity(new Intent(this, com.sehatscan360.app.ui.onboarding.OnboardingActivity.class));
            finish();
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            go(Prefs.isGuest(this) ? MainActivity.class : LoginActivity.class);
            return;
        }
        // The role is re-read from Firestore at every launch (not only from local storage).
        FirebaseFirestore.getInstance().collection("users").document(user.getUid()).get()
                .addOnSuccessListener(this::routeWithProfile)
                .addOnFailureListener(e -> go("admin".equals(Prefs.str(this, "role"))
                        ? AdminActivity.class : MainActivity.class));
    }

    private void routeWithProfile(DocumentSnapshot d) {
        if (d.exists()) {
            String role = d.getString("role");
            Prefs.put(this, "role", role == null ? "user" : role);
            Prefs.put(this, "name", d.getString("fullName") == null ? "" : d.getString("fullName"));
            Prefs.put(this, "username", d.getString("username") == null ? "" : d.getString("username"));
            Prefs.put(this, "email", d.getString("email") == null ? "" : d.getString("email"));
            go("admin".equals(role) ? AdminActivity.class : MainActivity.class);
        } else {
            go(MainActivity.class); // MainActivity checks for an admin-deleted account
        }
    }

    private void go(Class<?> target) {
        startActivity(new Intent(this, target));
        finish();
    }
}
