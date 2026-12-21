package com.sehatscan360.app.ui.admin;

import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.remote.AccountCleaner;
import com.sehatscan360.app.util.AuthErrors;
import com.sehatscan360.app.util.Net;
import com.sehatscan360.app.util.Thresholds;
import com.sehatscan360.app.util.Validators;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin: everything about one user. Full profile, EVERY scan (including the ones the user deleted,
 * which are kept), and full CRUD: add a scan, edit a note or level, restore, delete permanently,
 * edit the profile, send a password reset email, disable, delete the account.
 * Every view and action is written to auditLogs. A password is never shown.
 */
public class AdminUserActivity extends AppCompatActivity {
    private static final String[] TYPES = {"heart", "cough", "eyelid", "voice"};
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private String uid;
    private String usernameLower = "";
    private String role = "user";
    private String status = "active";
    private String email = "";
    private TextView tvInfo, tvScans;
    private LinearLayout llScans;
    private Button btnToggle, btnDelete;
    private DocumentSnapshot profile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_user);
        uid = getIntent().getStringExtra("uid");
        tvInfo = findViewById(R.id.tvInfo);
        tvScans = findViewById(R.id.tvScans);
        llScans = findViewById(R.id.llScans);
        btnToggle = findViewById(R.id.btnToggle);
        btnDelete = findViewById(R.id.btnDeleteUser);
        findViewById(R.id.btnBackAdmin).setOnClickListener(v -> finish());
        btnToggle.setOnClickListener(v -> toggleStatus());
        btnDelete.setOnClickListener(v -> askPasswordThenDelete());
        findViewById(R.id.btnAddScan).setOnClickListener(v -> addScanDialog());
        findViewById(R.id.btnEditUser).setOnClickListener(v -> editUserDialog());
        findViewById(R.id.btnResetPw).setOnClickListener(v -> sendReset());
        if (uid == null) { finish(); return; }
        AdminAudit.log("view_user", uid, "opened profile");
        load();
    }

    // ---------------------------------------------------------------- load / show

    private void load() {
        db.collection("users").document(uid).get().addOnSuccessListener(this::bind)
                .addOnFailureListener(e -> tvInfo.setText(R.string.err_generic));
        db.collection("users").document(uid).collection("scans")
                .orderBy("createdAt", Query.Direction.DESCENDING).get()
                .addOnSuccessListener(qs -> {
                    llScans.removeAllViews();
                    tvScans.setText(qs.isEmpty() ? getString(R.string.no_scans_admin)
                            : getString(R.string.scan_count_admin, qs.size()));
                    for (DocumentSnapshot d : qs.getDocuments()) llScans.addView(row(d));
                })
                .addOnFailureListener(e -> tvScans.setText(R.string.err_generic));
    }

    private View row(DocumentSnapshot d) {
        TextView t = new TextView(this);
        t.setPadding(0, 14, 0, 14);
        t.setTextColor(getColor(R.color.onSurfaceText));
        boolean gone = Boolean.TRUE.equals(d.getBoolean("deletedByUser"));
        Object m = d.get("metrics");
        String val = AdminScans.summary(d.getString("type"), m instanceof Map ? (Map<?, ?>) m : null);
        String line = nz(d.getString("type")) + "   " + val + "   " + nz(d.getString("level")).toUpperCase()
                + "\n" + ts(d.getTimestamp("createdAt"));
        if (gone) line += "   · " + getString(R.string.deleted_by_user);
        if ("admin".equals(d.getString("source"))) line += "   · " + getString(R.string.added_by_admin);
        t.setText(line);
        t.setAlpha(gone ? 0.6f : 1f);
        t.setOnClickListener(v -> scanDialog(d));
        return t;
    }

    private void bind(DocumentSnapshot d) {
        profile = d;
        if (!d.exists()) {
            tvInfo.setText(R.string.user_gone);
            btnToggle.setVisibility(View.GONE);
            btnDelete.setVisibility(View.GONE);
            return;
        }
        usernameLower = nz(d.getString("usernameLower"));
        email = nz(d.getString("email"));
        role = d.getString("role") == null ? "user" : d.getString("role");
        status = d.getString("status") == null ? "active" : d.getString("status");
        StringBuilder sb = new StringBuilder();
        line(sb, "Name", d.getString("fullName"));
        line(sb, "Username", "@" + nz(d.getString("username")));
        line(sb, "Email", d.getString("email"));
        line(sb, "Phone", d.getString("phone"));
        line(sb, "Date of birth", d.getString("dob"));
        line(sb, "Gender", d.getString("gender"));
        line(sb, "Role", role);
        line(sb, "Status", status);
        line(sb, "Created", ts(d.getTimestamp("createdAt")));
        line(sb, "Created by", d.getString("createdBy"));
        line(sb, "Last login", ts(d.getTimestamp("lastLoginAt")));
        line(sb, "App version", d.getString("appVersion"));
        line(sb, "User id", uid);
        tvInfo.setText(sb.toString());
        btnToggle.setText("disabled".equals(status) ? R.string.enable_account : R.string.disable_account);
        boolean isAdminAccount = "admin".equals(role);
        btnToggle.setVisibility(isAdminAccount ? View.GONE : View.VISIBLE);
        btnDelete.setVisibility(isAdminAccount ? View.GONE : View.VISIBLE);
        findViewById(R.id.btnEditUser).setVisibility(isAdminAccount ? View.GONE : View.VISIBLE);
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private void line(StringBuilder sb, String k, String v) {
        sb.append(k).append(": ").append(nz(v)).append('\n');
    }

    private String ts(Timestamp t) {
        return t == null ? "" : DateUtils.formatDateTime(this, t.toDate().getTime(),
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_SHOW_YEAR
                        | DateUtils.FORMAT_ABBREV_MONTH);
    }

    private void fail(Exception e) {
        Toast.makeText(this, R.string.err_generic, Toast.LENGTH_LONG).show();
    }

    // ---------------------------------------------------------------- scans: read / update / delete

    private void scanDialog(DocumentSnapshot d) {
        boolean gone = Boolean.TRUE.equals(d.getBoolean("deletedByUser"));
        StringBuilder sb = new StringBuilder();
        line(sb, "Type", d.getString("type"));
        Object m = d.get("metrics");
        if (m instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) m).entrySet()) sb.append(e.getKey()).append(": ").append(e.getValue()).append('\n');
        }
        line(sb, "Level", d.getString("level"));
        Long q = d.getLong("quality");
        line(sb, "Quality", q == null ? "" : q + "%");
        line(sb, "Taken", ts(d.getTimestamp("createdAt")));
        line(sb, "Updated", ts(d.getTimestamp("updatedAt")));
        line(sb, "Note", d.getString("note"));
        line(sb, "Source", d.getString("source") == null ? "app" : d.getString("source"));
        if (gone) line(sb, "Deleted by user", ts(d.getTimestamp("deletedAt")));
        line(sb, "Scan id", d.getId());
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.scan_details)
                .setMessage(sb.toString())
                .setPositiveButton(R.string.edit, (x, w) -> editScanDialog(d))
                .setNegativeButton(R.string.delete_permanently, (x, w) -> confirmDeleteScan(d));
        if (gone) b.setNeutralButton(R.string.restore, (x, w) -> restoreScan(d));
        else b.setNeutralButton(R.string.close, null);
        b.show();
    }

    private void restoreScan(DocumentSnapshot d) {
        d.getReference().update("deletedByUser", false, "updatedAt", FieldValue.serverTimestamp())
                .addOnSuccessListener(x -> {
                    AdminAudit.log("restore_scan", uid, "scan " + d.getId());
                    load();
                }).addOnFailureListener(this::fail);
    }

    private void editScanDialog(DocumentSnapshot d) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(56, 24, 56, 0);
        EditText note = text(box, R.string.note, nz(d.getString("note")), InputType.TYPE_CLASS_TEXT);
        Spinner level = new Spinner(this);
        String[] levels = {"green", "amber", "red", "none"};
        level.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, levels));
        for (int i = 0; i < levels.length; i++) if (levels[i].equals(d.getString("level"))) level.setSelection(i);
        box.addView(level);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.edit).setView(box)
                .setPositiveButton(R.string.save, (x, w) -> {
                    Map<String, Object> up = new HashMap<>();
                    up.put("note", note.getText().toString().trim());
                    up.put("level", levels[level.getSelectedItemPosition()]);
                    up.put("updatedAt", FieldValue.serverTimestamp());
                    d.getReference().update(up).addOnSuccessListener(r -> {
                        AdminAudit.log("edit_scan", uid, "scan " + d.getId());
                        load();
                    }).addOnFailureListener(this::fail);
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void confirmDeleteScan(DocumentSnapshot d) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_permanently)
                .setMessage(R.string.delete_scan_perm_msg)
                .setPositiveButton(R.string.delete, (x, w) -> d.getReference().delete()
                        .addOnSuccessListener(r -> {
                            AdminAudit.log("delete_scan", uid, "scan " + d.getId());
                            load();
                        }).addOnFailureListener(this::fail))
                .setNegativeButton(R.string.cancel, null).show();
    }

    // ---------------------------------------------------------------- scans: create

    private void addScanDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(56, 24, 56, 0);
        Spinner type = new Spinner(this);
        type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, TYPES));
        box.addView(type);
        EditText value = text(box, R.string.add_scan_value, "", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText note = text(box, R.string.note, "", InputType.TYPE_CLASS_TEXT);
        TextView hint = new TextView(this);
        hint.setText(R.string.add_scan_hint);
        hint.setTextSize(12);
        box.addView(hint);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.add_scan).setView(box)
                .setPositiveButton(R.string.save, (x, w) -> {
                    double v;
                    try { v = Double.parseDouble(value.getText().toString().trim()); }
                    catch (NumberFormatException e) { Toast.makeText(this, R.string.err_number, Toast.LENGTH_LONG).show(); return; }
                    String t = TYPES[type.getSelectedItemPosition()];
                    if (v < 0 || v > 300) { Toast.makeText(this, R.string.err_number, Toast.LENGTH_LONG).show(); return; }
                    createScan(t, v, note.getText().toString().trim());
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void createScan(String type, double v, String note) {
        DocumentReference ref = db.collection("users").document(uid).collection("scans").document();
        Map<String, Object> m = new HashMap<>();
        m.put("personId", "self");
        m.put("type", type);
        m.put("createdAt", new Timestamp(new Date()));
        m.put("updatedAt", FieldValue.serverTimestamp());
        m.put("quality", 100L);
        m.put("level", AdminScans.level(type, v, Thresholds.load(this)));
        m.put("note", note);
        m.put("modelVersion", "admin-entry");
        m.put("source", "admin");
        m.put("deletedByUser", false);
        m.put("metrics", AdminScans.metrics(type, v));
        m.put("waveform", new ArrayList<Double>());
        ref.set(m).addOnSuccessListener(x -> {
            AdminAudit.log("create_scan", uid, type + " " + v);
            load();
        }).addOnFailureListener(this::fail);
    }

    // ---------------------------------------------------------------- user: update / reset / disable / delete

    private void editUserDialog() {
        if (profile == null || !profile.exists()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(56, 24, 56, 0);
        EditText name = text(box, R.string.full_name, nz(profile.getString("fullName")), InputType.TYPE_CLASS_TEXT);
        EditText phone = text(box, R.string.phone, nz(profile.getString("phone")), InputType.TYPE_CLASS_PHONE);
        EditText dob = text(box, R.string.dob_hint, nz(profile.getString("dob")), InputType.TYPE_CLASS_TEXT);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.edit_user).setView(box)
                .setPositiveButton(R.string.save, (x, w) -> {
                    String n = name.getText().toString().trim();
                    String p = phone.getText().toString().trim();
                    int err = Validators.fullName(n);
                    if (err == 0 && !p.isEmpty()) err = Validators.phoneOptional(p);
                    if (err != 0) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return; }
                    db.collection("users").document(uid)
                            .update("fullName", n, "phone", p, "dob", dob.getText().toString().trim())
                            .addOnSuccessListener(r -> {
                                AdminAudit.log("edit_user", uid, "profile edited");
                                load();
                            }).addOnFailureListener(this::fail);
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void sendReset() {
        if (email.isEmpty()) return;
        FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                .addOnSuccessListener(x -> {
                    AdminAudit.log("send_reset", uid, "reset email sent");
                    Toast.makeText(this, R.string.reset_sent_admin, Toast.LENGTH_LONG).show();
                })
                .addOnFailureListener(e -> Toast.makeText(this, AuthErrors.map(e), Toast.LENGTH_LONG).show());
    }

    private EditText text(LinearLayout box, int hint, String value, int type) {
        EditText t = new EditText(this);
        t.setHint(hint);
        t.setText(value);
        t.setInputType(type);
        box.addView(t, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private void toggleStatus() {
        String next = "disabled".equals(status) ? "active" : "disabled";
        db.collection("users").document(uid).update("status", next)
                .addOnSuccessListener(x -> {
                    AdminAudit.log("disabled".equals(next) ? "disable_user" : "enable_user", uid, "status -> " + next);
                    load();
                })
                .addOnFailureListener(this::fail);
    }

    private void askPasswordThenDelete() {
        EditText pass = new EditText(this);
        pass.setHint(R.string.admin_password);
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(56, 24, 56, 0);
        box.addView(pass, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_user_title)
                .setMessage(R.string.delete_user_msg)
                .setView(box)
                .setPositiveButton(R.string.delete, (d, w) -> reauthThenDelete(pass.getText().toString()))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void reauthThenDelete(String password) {
        FirebaseUser admin = FirebaseAuth.getInstance().getCurrentUser();
        if (admin == null || admin.getEmail() == null) return;
        if (!Net.isOnline(this)) {
            Toast.makeText(this, R.string.err_network, Toast.LENGTH_LONG).show();
            return;
        }
        admin.reauthenticate(EmailAuthProvider.getCredential(admin.getEmail(), password))
                .addOnSuccessListener(r -> deleteEverything(admin))
                .addOnFailureListener(e -> Toast.makeText(this, AuthErrors.map(e), Toast.LENGTH_LONG).show());
    }

    /**
     * Admin-only, password-confirmed: delete all data, free the username and leave a tombstone.
     * The Firebase Auth record is removed the next time that person tries to log in.
     */
    private void deleteEverything(FirebaseUser admin) {
        Toast.makeText(this, R.string.deleting, Toast.LENGTH_SHORT).show();
        btnDelete.setEnabled(false);
        final String targetUid = uid, uname = usernameLower;
        AppDatabase.IO.execute(() -> {
            try {
                Map<String, Object> log = new HashMap<>();
                log.put("adminUid", admin.getUid());
                log.put("action", "delete_user");
                log.put("targetUid", targetUid);
                log.put("details", "deleted data and username @" + uname);
                log.put("createdAt", FieldValue.serverTimestamp());
                com.google.android.gms.tasks.Tasks.await(db.collection("auditLogs").add(log),
                        30, java.util.concurrent.TimeUnit.SECONDS);

                Map<String, Object> tomb = new HashMap<>();
                tomb.put("deletedAt", FieldValue.serverTimestamp());
                tomb.put("deletedBy", admin.getUid());
                com.google.android.gms.tasks.Tasks.await(
                        db.collection("deletedAccounts").document(targetUid).set(tomb),
                        30, java.util.concurrent.TimeUnit.SECONDS);

                AccountCleaner.deleteAllData(targetUid, uname);
                runOnUiThread(() -> {
                    Toast.makeText(this, R.string.user_deleted, Toast.LENGTH_LONG).show();
                    finish();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    btnDelete.setEnabled(true);
                    Toast.makeText(this, R.string.err_generic, Toast.LENGTH_LONG).show();
                });
            }
        });
    }
}
