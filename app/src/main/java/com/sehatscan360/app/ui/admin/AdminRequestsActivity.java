package com.sehatscan360.app.ui.admin;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.sehatscan360.app.R;

import java.util.ArrayList;
import java.util.List;

/** Restore requests: a user asks to get a scan back that they deleted. The admin decides. */
public class AdminRequestsActivity extends AppCompatActivity {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final List<DocumentSnapshot> docs = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_requests);
        findViewById(R.id.btnBackReq).setOnClickListener(v -> finish());
        empty = findViewById(R.id.tvReqEmpty);
        ListView list = findViewById(R.id.lvReq);
        list.setEmptyView(empty);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_2, android.R.id.text1, new ArrayList<>()) {
            @Override
            public android.view.View getView(int pos, android.view.View cv, android.view.ViewGroup parent) {
                android.view.View v = super.getView(pos, cv, parent);
                DocumentSnapshot d = docs.get(pos);
                Timestamp t = d.getTimestamp("createdAt");
                String when = t == null ? "" : DateUtils.formatDateTime(AdminRequestsActivity.this,
                        t.toDate().getTime(), DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH);
                ((TextView) v.findViewById(android.R.id.text1)).setText(nz(d.getString("userName"))
                        + " (@" + nz(d.getString("username")) + ")");
                ((TextView) v.findViewById(android.R.id.text2)).setText(nz(d.getString("scanTitle")) + "  ·  " + when);
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> decide(docs.get(pos)));
        load();
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private void load() {
        db.collection("restoreRequests").whereEqualTo("status", "pending").get()
                .addOnSuccessListener(qs -> {
                    docs.clear();
                    docs.addAll(qs.getDocuments());
                    adapter.clear();
                    for (int i = 0; i < docs.size(); i++) adapter.add("x");
                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> empty.setText(R.string.err_generic));
    }

    private void decide(DocumentSnapshot req) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.restore_request)
                .setMessage(getString(R.string.restore_request_msg, nz(req.getString("userName")),
                        nz(req.getString("scanTitle"))))
                .setPositiveButton(R.string.approve, (d, w) -> apply(req, true))
                .setNegativeButton(R.string.reject, (d, w) -> apply(req, false))
                .setNeutralButton(R.string.cancel, null)
                .show();
    }

    private void apply(DocumentSnapshot req, boolean approve) {
        String uid = req.getString("uid"), scanId = req.getString("scanId");
        String adminUid = FirebaseAuth.getInstance().getUid();
        if (uid == null || scanId == null || adminUid == null) return;
        WriteBatch b = db.batch();
        if (approve) {
            b.update(db.collection("users").document(uid).collection("scans").document(scanId),
                    "deletedByUser", false, "updatedAt", FieldValue.serverTimestamp());
        }
        b.update(req.getReference(), "status", approve ? "approved" : "rejected",
                "decidedBy", adminUid, "decidedAt", FieldValue.serverTimestamp());
        b.commit().addOnSuccessListener(x -> {
            AdminAudit.log(approve ? "approve_restore" : "reject_restore", uid, "scan " + scanId);
            Toast.makeText(this, approve ? R.string.restore_approved : R.string.restore_rejected,
                    Toast.LENGTH_LONG).show();
            load();
        }).addOnFailureListener(e -> Toast.makeText(this, R.string.err_generic, Toast.LENGTH_LONG).show());
    }
}
