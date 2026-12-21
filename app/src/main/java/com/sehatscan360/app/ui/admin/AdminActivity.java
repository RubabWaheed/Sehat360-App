package com.sehatscan360.app.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.AggregateSource;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.auth.LoginActivity;
import com.sehatscan360.app.util.Prefs;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin portal home. The role is checked from Firestore every time it opens, and every
 * action is also enforced by the Firestore rules (not only by this screen).
 */
public class AdminActivity extends AppCompatActivity {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private UserAdapter adapter;
    private TextView tvUsers, tvScans, tvStatus, tvGuests;
    private boolean verified;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);
        tvUsers = findViewById(R.id.tvStatUsers);
        tvScans = findViewById(R.id.tvStatScans);
        tvStatus = findViewById(R.id.tvAdminStatus);
        tvGuests = findViewById(R.id.tvStatGuests);
        findViewById(R.id.cardGuests).setOnClickListener(v -> showGuestDays());
        findViewById(R.id.btnRequests).setOnClickListener(v ->
                startActivity(new Intent(this, AdminRequestsActivity.class)));
        findViewById(R.id.btnCreateUser).setOnClickListener(v -> showCreateUser());
        findViewById(R.id.btnAllScans).setOnClickListener(v ->
                startActivity(new Intent(this, AdminAllScansActivity.class)));

        adapter = new UserAdapter(u -> {
            Intent i = new Intent(this, AdminUserActivity.class);
            i.putExtra("uid", u.uid);
            startActivity(i);
        });
        RecyclerView rv = findViewById(R.id.rvUsers);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        EditText search = findViewById(R.id.etSearch);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { adapter.filter(s.toString()); }
        });
        findViewById(R.id.btnAudit).setOnClickListener(v ->
                startActivity(new Intent(this, AdminAuditActivity.class)));
        findViewById(R.id.btnAdminLogout).setOnClickListener(v ->
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.logout_title)
                        .setMessage(R.string.logout_msg)
                        .setPositiveButton(R.string.logout_yes, (d, w) -> logout())
                        .setNegativeButton(R.string.cancel, null)
                        .show());

        verifyAdmin();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (verified) load();
    }

    private void verifyAdmin() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) { toLogin(); return; }
        db.collection("users").document(u.getUid()).get()
                .addOnSuccessListener(d -> {
                    if (d.exists() && "admin".equals(d.getString("role"))
                            && !"disabled".equals(d.getString("status"))) {
                        verified = true;
                        load();
                    } else {
                        Toast.makeText(this, R.string.err_not_admin, Toast.LENGTH_LONG).show();
                        logout();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, R.string.err_network, Toast.LENGTH_LONG).show();
                    toLogin();
                });
    }

    private void load() {
        tvStatus.setText(R.string.loading);
        db.collection("users").count().get(AggregateSource.SERVER)
                .addOnSuccessListener(r -> tvUsers.setText(String.valueOf(r.getCount())))
                .addOnFailureListener(e -> tvUsers.setText("-"));
        db.collectionGroup("scans").count().get(AggregateSource.SERVER)
                .addOnSuccessListener(r -> tvScans.setText(String.valueOf(r.getCount())))
                .addOnFailureListener(e -> tvScans.setText("-"));

        loadGuests();
        db.collection("users").orderBy("createdAt", Query.Direction.DESCENDING).limit(100).get()
                .addOnSuccessListener(qs -> {
                    List<UserAdapter.UserItem> list = new ArrayList<>();
                    for (DocumentSnapshot d : qs.getDocuments()) {
                        UserAdapter.UserItem it = new UserAdapter.UserItem();
                        it.uid = d.getId();
                        it.fullName = nz(d.getString("fullName"));
                        it.username = nz(d.getString("username"));
                        it.email = nz(d.getString("email"));
                        it.status = d.getString("status") == null ? "active" : d.getString("status");
                        it.role = d.getString("role") == null ? "user" : d.getString("role");
                        list.add(it);
                    }
                    adapter.setAll(list);
                    EditText search = findViewById(R.id.etSearch);
                    adapter.filter(search.getText().toString());
                    tvStatus.setText(list.isEmpty() ? getString(R.string.no_users) : "");
                })
                .addOnFailureListener(e -> tvStatus.setText(R.string.err_generic));
    }

    private final List<String> guestLines = new ArrayList<>();

    private void loadGuests() {
        db.collection("guestStats").get().addOnSuccessListener(qs -> {
            long total = 0;
            List<DocumentSnapshot> days = new ArrayList<>(qs.getDocuments());
            java.util.Collections.sort(days, (a, b) -> b.getId().compareTo(a.getId()));
            guestLines.clear();
            for (DocumentSnapshot d : days) {
                long h = lng(d, "heart"), c = lng(d, "cough"), e = lng(d, "eyelid"), v = lng(d, "voice");
                total += h + c + e + v;
                if (guestLines.size() < 14) {
                    guestLines.add(getString(R.string.guest_day_line, d.getId(), lng(d, "sessions"),
                            h + c + e + v, h, c, e, v));
                }
            }
            tvGuests.setText(String.valueOf(total));
        }).addOnFailureListener(e -> tvGuests.setText("-"));
    }

    private static long lng(DocumentSnapshot d, String k) {
        Long v = d.getLong(k);
        return v == null ? 0 : v;
    }

    private void showGuestDays() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.guest_activity)
                .setMessage(guestLines.isEmpty() ? getString(R.string.guest_none)
                        : android.text.TextUtils.join("\n\n", guestLines))
                .setPositiveButton(R.string.ok, null).show();
    }

    private void showCreateUser() {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(56, 24, 56, 0);
        EditText n = field(box, R.string.full_name, android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText u = field(box, R.string.username, android.text.InputType.TYPE_CLASS_TEXT);
        EditText e = field(box, R.string.email, android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText p = field(box, R.string.password, android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        androidx.appcompat.app.AlertDialog dlg = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.create_user).setMessage(R.string.create_user_info).setView(box)
                .setPositiveButton(R.string.save, null).setNegativeButton(R.string.cancel, null).create();
        dlg.setOnShowListener(x -> dlg.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = n.getText().toString().trim();
            String user = u.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            String mail = e.getText().toString().trim();
            String pass = p.getText().toString();
            int err = com.sehatscan360.app.util.Validators.fullName(name);
            if (err == 0) err = com.sehatscan360.app.util.Validators.username(user);
            if (err == 0) err = com.sehatscan360.app.util.Validators.email(mail);
            if (err == 0) err = com.sehatscan360.app.util.Validators.password(pass);
            if (err != 0) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return; }
            if (!com.sehatscan360.app.util.Net.isOnline(this)) {
                Toast.makeText(this, R.string.err_network, Toast.LENGTH_LONG).show();
                return;
            }
            dlg.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setEnabled(false);
            AdminUserCreator.create(this, name, user, mail, pass, new AdminUserCreator.Callback() {
                @Override public void onDone() {
                    dlg.dismiss();
                    Toast.makeText(AdminActivity.this, R.string.user_created, Toast.LENGTH_LONG).show();
                    load();
                }
                @Override public void onError(int msgRes) {
                    dlg.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setEnabled(true);
                    Toast.makeText(AdminActivity.this, msgRes, Toast.LENGTH_LONG).show();
                }
            });
        }));
        dlg.show();
    }

    private EditText field(android.widget.LinearLayout box, int hint, int type) {
        EditText t = new EditText(this);
        t.setHint(hint);
        t.setInputType(type);
        box.addView(t, new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private void logout() {
        FirebaseAuth.getInstance().signOut();
        Prefs.clearSession(this);
        toLogin();
    }

    private void toLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
    }
}
