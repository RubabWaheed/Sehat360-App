package com.sehatscan360.app.ui.history;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.sync.SyncWorker;
import com.sehatscan360.app.ui.common.ScanAdapter;
import com.sehatscan360.app.util.Prefs;
import com.sehatscan360.app.util.Session;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scans the user deleted. They are kept for the admin; the user can ask to get one back and the
 * admin approves or rejects the request.
 */
public class DeletedScansActivity extends AppCompatActivity {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final List<ScanEntity> items = new ArrayList<>();
    private final Map<String, String> status = new HashMap<>(); // scanId -> pending/approved/rejected
    private RecyclerView.Adapter<VH> adapter;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_deleted);
        tvEmpty = findViewById(R.id.tvDelEmpty);
        findViewById(R.id.btnBackDel).setOnClickListener(v -> finish());
        RecyclerView rv = findViewById(R.id.rvDeleted);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecyclerView.Adapter<VH>() {
            @NonNull @Override
            public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
                return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_deleted, p, false));
            }

            @Override
            public void onBindViewHolder(@NonNull VH h, int i) {
                ScanEntity s = items.get(i);
                h.title.setText(ScanAdapter.titleFor(DeletedScansActivity.this, s));
                h.sub.setText(getString(R.string.deleted_on, DateUtils.formatDateTime(DeletedScansActivity.this,
                        s.deletedAt, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH)));
                String st = status.get(s.id);
                if (st == null) {
                    h.btn.setText(R.string.request_restore);
                    h.btn.setEnabled(true);
                    h.btn.setOnClickListener(v -> request(s));
                } else {
                    h.btn.setEnabled(false);
                    h.btn.setText("pending".equals(st) ? R.string.request_pending
                            : "approved".equals(st) ? R.string.request_approved : R.string.request_rejected);
                }
            }

            @Override
            public int getItemCount() { return items.size(); }
        };
        rv.setAdapter(adapter);

        AppDatabase.get(this).scanDao().observeDeleted(Session.uid()).observe(this, list -> {
            items.clear();
            if (list != null) items.addAll(list);
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            adapter.notifyDataSetChanged();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Session.isSignedIn()) return;
        SyncWorker.enqueue(this); // an approved scan comes back with the next sync
        db.collection("restoreRequests").whereEqualTo("uid", Session.uid()).get()
                .addOnSuccessListener(qs -> {
                    status.clear();
                    for (DocumentSnapshot d : qs.getDocuments()) {
                        status.put(d.getString("scanId"), d.getString("status"));
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    private void request(ScanEntity s) {
        Map<String, Object> m = new HashMap<>();
        m.put("uid", Session.uid());
        m.put("scanId", s.id);
        m.put("scanTitle", ScanAdapter.titleFor(this, s));
        m.put("userName", Prefs.str(this, "name"));
        m.put("username", Prefs.str(this, "username"));
        m.put("status", "pending");
        m.put("createdAt", FieldValue.serverTimestamp());
        db.collection("restoreRequests").document(s.id).set(m)
                .addOnSuccessListener(x -> {
                    status.put(s.id, "pending");
                    adapter.notifyDataSetChanged();
                    Toast.makeText(this, R.string.request_sent, Toast.LENGTH_LONG).show();
                })
                .addOnFailureListener(e -> Toast.makeText(this, R.string.err_network, Toast.LENGTH_LONG).show());
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView title, sub;
        final Button btn;

        VH(View v) {
            super(v);
            title = v.findViewById(R.id.dTitle);
            sub = v.findViewById(R.id.dSub);
            btn = v.findViewById(R.id.dBtn);
        }
    }
}
