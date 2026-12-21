package com.sehatscan360.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.sehatscan360.app.BuildConfig;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.MainActivity;
import com.sehatscan360.app.ui.admin.AdminActivity;
import com.sehatscan360.app.util.AuthErrors;
import com.sehatscan360.app.util.Prefs;
import com.sehatscan360.app.util.Validators;

import java.util.HashMap;
import java.util.Map;

/**
 * Log in with a username or an email. A username is looked up in usernames/{name}
 * to find the email, then Firebase signs in with email and password.
 */
public class LoginActivity extends AppCompatActivity {
    private TextInputLayout tilId, tilPass;
    private TextInputEditText etId, etPass;
    private Button btnLogin;
    private ProgressBar progress;
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        tilId = findViewById(R.id.tilId);
        tilPass = findViewById(R.id.tilPass);
        etId = findViewById(R.id.etId);
        etPass = findViewById(R.id.etPass);
        btnLogin = findViewById(R.id.btnLogin);
        progress = findViewById(R.id.progress);

        btnLogin.setOnClickListener(v -> attemptLogin());
        findViewById(R.id.btnLang).setOnClickListener(v -> com.sehatscan360.app.ui.common.LanguageDialog.show(this));
        findViewById(R.id.btnForgot).setOnClickListener(v ->
                startActivity(new Intent(this, ForgotActivity.class)));
        findViewById(R.id.btnSignup).setOnClickListener(v ->
                startActivity(new Intent(this, SignupActivity.class)));
        findViewById(R.id.btnGuest).setOnClickListener(v -> {
            Prefs.setGuest(this, true);
            com.sehatscan360.app.data.remote.GuestStats.session();
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        });
    }

    private void setLoading(boolean on) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!on);
    }

    private void attemptLogin() {
        tilId.setError(null);
        tilPass.setError(null);
        String input = etId.getText() == null ? "" : etId.getText().toString().trim();
        String pass = etPass.getText() == null ? "" : etPass.getText().toString();
        boolean bad = false;
        if (input.isEmpty()) { tilId.setError(getString(R.string.err_login_id)); bad = true; }
        if (pass.isEmpty()) { tilPass.setError(getString(R.string.err_pass_required)); bad = true; }
        if (bad) return;

        setLoading(true);
        if (input.contains("@")) {
            if (Validators.email(input) != 0) {
                setLoading(false);
                tilId.setError(getString(R.string.err_email));
                return;
            }
            signIn(input.toLowerCase(), pass);
        } else {
            db.collection("usernames").document(input.toLowerCase()).get()
                    .addOnSuccessListener(d -> {
                        String email = d.exists() ? d.getString("email") : null;
                        if (email == null) {
                            // same text as a wrong password, so nobody can test which usernames exist
                            fail(R.string.err_bad_login);
                        } else {
                            signIn(email, pass);
                        }
                    })
                    .addOnFailureListener(e -> fail(AuthErrors.map(e)));
        }
    }

    private void signIn(String email, String pass) {
        auth.signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener(r -> checkProfile(r.getUser()))
                .addOnFailureListener(e -> fail(AuthErrors.map(e)));
    }

    private void fail(int msgRes) {
        setLoading(false);
        tilPass.setError(getString(msgRes));
    }

    /** After sign-in: check the profile exists, is not disabled, then route by role. */
    private void checkProfile(FirebaseUser user) {
        db.collection("users").document(user.getUid()).get(Source.SERVER)
                .addOnSuccessListener(d -> {
                    if (d.exists()) {
                        afterProfile(user, d);
                    } else {
                        db.collection("deletedAccounts").document(user.getUid()).get()
                                .addOnSuccessListener(t -> {
                                    if (t.exists()) {
                                        showRemoved(user);
                                    } else {
                                        auth.signOut();
                                        fail(R.string.err_generic);
                                    }
                                })
                                .addOnFailureListener(e -> { auth.signOut(); fail(AuthErrors.map(e)); });
                    }
                })
                .addOnFailureListener(e -> { auth.signOut(); fail(AuthErrors.map(e)); });
    }

    private void afterProfile(FirebaseUser user, DocumentSnapshot d) {
        if ("disabled".equals(d.getString("status"))) {
            auth.signOut();
            fail(R.string.err_disabled);
            return;
        }
        String role = d.getString("role");
        Prefs.setGuest(this, false);
        Prefs.put(this, "role", role == null ? "user" : role);
        Prefs.put(this, "name", d.getString("fullName") == null ? "" : d.getString("fullName"));
        Prefs.put(this, "username", d.getString("username") == null ? "" : d.getString("username"));
        Prefs.put(this, "email", d.getString("email") == null ? "" : d.getString("email"));
        if (d.getTimestamp("createdAt") != null) {
            Prefs.put(this, "memberSince", d.getTimestamp("createdAt").toDate().getTime());
        }
        Map<String, Object> upd = new HashMap<>();
        upd.put("lastLoginAt", FieldValue.serverTimestamp());
        upd.put("appVersion", BuildConfig.VERSION_NAME);
        db.collection("users").document(user.getUid()).update(upd);

        Intent i = new Intent(this, "admin".equals(role) ? AdminActivity.class : MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
    }

    /** S11: the administrator removed this account. Clean up the leftover Firebase Auth record. */
    private void showRemoved(FirebaseUser user) {
        setLoading(false);
        user.delete().addOnCompleteListener(t -> auth.signOut());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.account_removed_title)
                .setMessage(R.string.account_removed_msg)
                .setPositiveButton(R.string.ok, null)
                .show();
    }
}
