package com.sehatscan360.app.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.CardUi;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin: the most recent scans of ALL registered users (not guests), newest first, with filters.
 * Guest scans are only counted (no content is ever stored for guests).
 */
public class AdminAllScansActivity extends AppCompatActivity {
    private static final String[] FILTERS = {"all", "heart", "cough", "eyelid", "voice", "deleted"};

    private LinearLayout list;
    private TextView summary;
    private final List<Row> rows = new ArrayList<>();
    private final Map<String, String> names = new HashMap<>();
    private String filter = "all";

    private static final class Row {
        String uid, type, level, summary, id;
        long at;
        boolean deleted;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvCTitle)).setText(R.string.as_title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(R.string.as_intro);
        LinearLayout root = findViewById(R.id.cContent);

        ChipGroup chips = new ChipGroup(this);
        chips.setSingleSelection(true);
        chips.setSelectionRequired(true);
        String[] labels = {getString(R.string.as_all), getString(R.string.as_heart), getString(R.string.as_cough),
                getString(R.string.as_eyelid), getString(R.string.as_voice), getString(R.string.as_deleted)};
        for (int i = 0; i < labels.length; i++) {
            Chip c = new Chip(this);
            c.setText(labels[i]);
            c.setCheckable(true);
            c.setId(5000 + i);
            chips.addView(c);
            if (i == 0) c.setChecked(true);
        }
        chips.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            filter = FILTERS[ids.get(0) - 5000];
            render();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = CardUi.dp(this, 12);
        root.addView(chips, lp);

        summary = CardUi.text(this, root, getString(R.string.loading), 13, false, com.google.android.material.R.attr.colorOnSurfaceVariant, false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);
        load();
    }

    private void load() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users").limit(500).get().addOnSuccessListener(qs -> {
            for (DocumentSnapshot d : qs.getDocuments()) {
                String n = d.getString("fullName");
                if (n == null || n.isEmpty()) n = d.getString("username");
                names.put(d.getId(), n == null ? d.getId() : n);
            }
            loadScans(db);
        }).addOnFailureListener(e -> loadScans(db));
    }

    private void addDoc(DocumentSnapshot d) {
        Row r = new Row();
        r.id = d.getId();
        r.uid = d.getReference().getParent().getParent() == null ? "" : d.getReference().getParent().getParent().getId();
        r.type = d.getString("type") == null ? "" : d.getString("type");
        r.level = d.getString("level") == null ? "none" : d.getString("level");
        Timestamp t = d.getTimestamp("createdAt");
        r.at = t == null ? 0 : t.toDate().getTime();
        Object m = d.get("metrics");
        r.summary = AdminScans.summary(r.type, m instanceof Map ? (Map<?, ?>) m : null);
        r.deleted = Boolean.TRUE.equals(d.getBoolean("deletedByUser"));
        rows.add(r);
    }

    private void loadScans(FirebaseFirestore db) {
        db.collectionGroup("scans").limit(500).get().addOnSuccessListener(qs -> {
            rows.clear();
            for (DocumentSnapshot d : qs.getDocuments()) addDoc(d);
            if (rows.isEmpty()) { loadPerUser(db); return; }
            Collections.sort(rows, (a, b) -> Long.compare(b.at, a.at));
            render();
        }).addOnFailureListener(e -> loadPerUser(db)); // old rules without the collection-group rule
    }

    /** Fallback: read users/{uid}/scans one user at a time (works with the basic per-user rules). */
    private void loadPerUser(FirebaseFirestore db) {
        rows.clear();
        final List<String> uids = new ArrayList<>(names.keySet());
        if (uids.isEmpty()) { summary.setText(R.string.as_error); return; }
        final int[] left = {uids.size()};
        final boolean[] anyOk = {false};
        for (String uid : uids) {
            db.collection("users").document(uid).collection("scans").limit(100).get()
                    .addOnSuccessListener(qs -> {
                        anyOk[0] = true;
                        for (DocumentSnapshot d : qs.getDocuments()) addDoc(d);
                        done(left, anyOk);
                    })
                    .addOnFailureListener(e -> done(left, anyOk));
        }
    }

    private void done(int[] left, boolean[] anyOk) {
        if (--left[0] > 0) return;
        if (!anyOk[0]) { summary.setText(R.string.as_error); return; }
        Collections.sort(rows, (a, b) -> Long.compare(b.at, a.at));
        render();
    }

    private void render() {
        list.removeAllViews();
        int heart = 0, cough = 0, eye = 0, voice = 0, del = 0, shown = 0;
        for (Row r : rows) {
            switch (r.type) {
                case "heart": heart++; break;
                case "cough": cough++; break;
                case "eyelid": eye++; break;
                case "voice": voice++; break;
                default: break;
            }
            if (r.deleted) del++;
        }
        summary.setText(getString(R.string.as_counts, rows.size(), heart, cough, eye, voice, del));
        SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        for (Row r : rows) {
            if (filter.equals("deleted") ? !r.deleted : (!filter.equals("all") && !filter.equals(r.type))) continue;
            if (++shown > 150) break;
            int col = "red".equals(r.level) ? R.color.status_red : "amber".equals(r.level) ? R.color.status_amber
                    : "green".equals(r.level) ? R.color.status_green : 0;
            String who = names.containsKey(r.uid) ? names.get(r.uid) : r.uid;
            String title = who + ": " + r.type + (r.summary.isEmpty() ? "" : " (" + r.summary + ")");
            String body = (r.at == 0 ? "" : f.format(new Date(r.at))) + "  \u2022  " + r.level.toUpperCase(Locale.ROOT)
                    + (r.deleted ? "  \u2022  " + getString(R.string.as_deleted_flag) : "");
            LinearLayout c = CardUi.card(this, list, title, body, col);
            c.setOnClickListener(v -> startActivity(new Intent(this, AdminUserActivity.class).putExtra("uid", r.uid)));
        }
        if (shown == 0) CardUi.card(this, list, null, getString(R.string.as_none), 0);
    }
}
