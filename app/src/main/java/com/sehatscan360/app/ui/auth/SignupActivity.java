package com.sehatscan360.app.ui.auth;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.sehatscan360.app.BuildConfig;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.ui.MainActivity;
import com.sehatscan360.app.util.AuthErrors;
import com.sehatscan360.app.util.Prefs;
import com.sehatscan360.app.util.Validators;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Sign up with a guaranteed unique username: usernames/{lower} is a document id, so it can
 * exist only once. The account, the username and the profile are created in this order:
 * 1) Auth user  2) Firestore transaction (username + profile)  3) undo the Auth user if taken.
 */
public class SignupActivity extends AppCompatActivity {
    private TextInputLayout tilName, tilUser, tilEmail, tilPhone, tilDob, tilPass, tilConfirm;
    private TextInputEditText etName, etUser, etEmail, etPhone, etDob, etPass, etConfirm;
    private CheckBox cbTerms;
    private Button btnCreate;
    private ProgressBar progress;
    private LinearProgressIndicator strength;
    private Calendar dob;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingCheck;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);
        tilName = findViewById(R.id.tilName);
        tilUser = findViewById(R.id.tilUser);
        tilEmail = findViewById(R.id.tilEmail);
        tilPhone = findViewById(R.id.tilPhone);
        tilDob = findViewById(R.id.tilDob);
        tilPass = findViewById(R.id.tilPass);
        tilConfirm = findViewById(R.id.tilConfirm);
        etName = findViewById(R.id.etName);
        etUser = findViewById(R.id.etUser);
        etEmail = findViewById(R.id.etEmail);
        etPhone = findViewById(R.id.etPhone);
        etDob = findViewById(R.id.etDob);
        etPass = findViewById(R.id.etPass);
        etConfirm = findViewById(R.id.etConfirm);
        cbTerms = findViewById(R.id.cbTerms);
        btnCreate = findViewById(R.id.btnCreate);
        progress = findViewById(R.id.progress);
        strength = findViewById(R.id.strength);

        etDob.setOnClickListener(v -> pickDob());
        findViewById(R.id.btnBackLogin).setOnClickListener(v -> finish());
        btnCreate.setOnClickListener(v -> submit());

        etPass.addTextChangedListener(new SimpleWatcher(s ->
                strength.setProgress(Validators.passwordStrength(s) * 20)));
        etUser.addTextChangedListener(new SimpleWatcher(this::scheduleUsernameCheck));
    }

    private void pickDob() {
        Calendar c = dob != null ? dob : Calendar.getInstance();
        if (dob == null) c.add(Calendar.YEAR, -20);
        DatePickerDialog d = new DatePickerDialog(this, (view, y, m, day) -> {
            dob = Calendar.getInstance();
            dob.set(y, m, day, 0, 0, 0);
            etDob.setText(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, day));
            tilDob.setError(null);
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMaxDate(System.currentTimeMillis());
        d.show();
    }

    /** Live availability hint. It is only a hint, the transaction in submit() is the real check. */
    private void scheduleUsernameCheck(String text) {
        if (pendingCheck != null) handler.removeCallbacks(pendingCheck);
        String lower = text.trim().toLowerCase();
        tilUser.setHelperText(null);
        if (lower.isEmpty()) { tilUser.setError(null); return; }
        int err = Validators.username(lower);
        if (err != 0) { tilUser.setError(getString(err)); return; }
        tilUser.setError(null);
        pendingCheck = () -> db.collection("usernames").document(lower).get()
                .addOnSuccessListener(d -> {
                    String now = etUser.getText() == null ? "" : etUser.getText().toString().trim().toLowerCase();
                    if (!now.equals(lower)) return;
                    if (d.exists()) tilUser.setError(getString(R.string.err_username_taken));
                    else tilUser.setHelperText(getString(R.string.username_available));
                });
        handler.postDelayed(pendingCheck, 500);
    }

    private void setLoading(boolean on) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        btnCreate.setEnabled(!on);
    }

    private static String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString();
    }

    private boolean setErr(TextInputLayout til, int res) {
        til.setError(res == 0 ? null : getString(res));
        return res != 0;
    }

    private void submit() {
        String name = text(etName).trim();
        String user = text(etUser).trim().toLowerCase();
        String email = text(etEmail).trim().toLowerCase();
        String phone = text(etPhone).trim();
        String pass = text(etPass);
        String conf = text(etConfirm);

        boolean bad = false;
        bad |= setErr(tilName, Validators.fullName(name));
        bad |= setErr(tilUser, Validators.username(user));
        bad |= setErr(tilEmail, Validators.email(email));
        bad |= setErr(tilPhone, Validators.phoneOptional(phone));
        bad |= setErr(tilDob, Validators.dob(dob));
        bad |= setErr(tilPass, Validators.password(pass));
        bad |= setErr(tilConfirm, Validators.confirm(pass, conf));
        if (!cbTerms.isChecked()) {
            Toast.makeText(this, R.string.err_terms, Toast.LENGTH_LONG).show();
            bad = true;
        }
        if (bad) return;

        setLoading(true);
        // quick pre-check so we do not create an Auth user for a name that is already taken
        db.collection("usernames").document(user).get()
                .addOnSuccessListener(d -> {
                    if (d.exists()) {
                        setLoading(false);
                        tilUser.setError(getString(R.string.err_username_taken));
                    } else {
                        createAccount(name, user, email, phone, pass);
                    }
                })
                .addOnFailureListener(e -> { setLoading(false); showError(e); });
    }

    private void createAccount(String name, String userLower, String email, String phone, String pass) {
        auth.createUserWithEmailAndPassword(email, pass)
                .addOnSuccessListener(r -> reserveUsernameAndProfile(r.getUser(), name, userLower, email, phone))
                .addOnFailureListener(e -> {
                    setLoading(false);
                    int res = AuthErrors.map(e);
                    if (res == R.string.err_email_in_use) tilEmail.setError(getString(res));
                    else showError(e);
                });
    }

    private void reserveUsernameAndProfile(FirebaseUser fu, String name, String userLower,
                                           String email, String phone) {
        DocumentReference nameRef = db.collection("usernames").document(userLower);
        DocumentReference userRef = db.collection("users").document(fu.getUid());

        Map<String, Object> nameDoc = new HashMap<>();
        nameDoc.put("uid", fu.getUid());
        nameDoc.put("email", email);
        nameDoc.put("createdAt", FieldValue.serverTimestamp());

        Map<String, Object> profile = new HashMap<>();
        profile.put("fullName", name);
        profile.put("username", userLower);
        profile.put("usernameLower", userLower);
        profile.put("email", email);
        profile.put("phone", phone);
        profile.put("dob", etDob.getText() == null ? "" : etDob.getText().toString());
        profile.put("gender", "");
        profile.put("photoUrl", "");
        profile.put("role", "user");
        profile.put("status", "active");
        profile.put("language", "en");
        profile.put("theme", "system");
        profile.put("cloudBackup", true);
        profile.put("createdAt", FieldValue.serverTimestamp());
        profile.put("lastLoginAt", FieldValue.serverTimestamp());
        profile.put("appVersion", BuildConfig.VERSION_NAME);

        db.runTransaction(tr -> {
            if (tr.get(nameRef).exists()) {
                throw new FirebaseFirestoreException("USERNAME_TAKEN",
                        FirebaseFirestoreException.Code.ABORTED);
            }
            tr.set(nameRef, nameDoc);
            tr.set(userRef, profile);
            return null;
        }).addOnSuccessListener(x -> {
            fu.sendEmailVerification();
            Prefs.setGuest(this, false);
            Prefs.put(this, "role", "user");
            Prefs.put(this, "name", name);
            Prefs.put(this, "username", userLower);
            Prefs.put(this, "email", email);
            Prefs.put(this, "memberSince", System.currentTimeMillis());
            // guest scans move into the new account and sync later
            AppDatabase.IO.execute(() -> AppDatabase.get(getApplicationContext())
                    .scanDao().adoptGuestScans(fu.getUid()));
            Toast.makeText(this, R.string.verify_sent, Toast.LENGTH_LONG).show();
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        }).addOnFailureListener(e -> {
            fu.delete(); // undo the Auth account so the email is not left half-registered
            setLoading(false);
            if (e instanceof FirebaseFirestoreException && "USERNAME_TAKEN".equals(e.getMessage())) {
                tilUser.setError(getString(R.string.err_username_taken));
            } else {
                showError(e);
            }
        });
    }

    private void showError(Exception e) {
        int res = (e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.UNAVAILABLE)
                ? R.string.err_network
                : (e instanceof FirebaseNetworkException ? R.string.err_network : AuthErrors.map(e));
        Toast.makeText(this, res, Toast.LENGTH_LONG).show();
    }

    /** Tiny TextWatcher that hands the new text to a callback. */
    private static class SimpleWatcher implements TextWatcher {
        interface Cb { void on(String s); }
        private final Cb cb;
        SimpleWatcher(Cb cb) { this.cb = cb; }
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
        @Override public void afterTextChanged(Editable s) { cb.on(s.toString()); }
    }
}
