package com.sehatscan360.app.ui.admin;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.sehatscan360.app.R;

import java.util.ArrayList;
import java.util.List;

/** Read-only list of admin actions. The rules forbid editing or deleting audit entries. */
public class AdminAuditActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_audit);
        findViewById(R.id.btnBackAudit).setOnClickListener(v -> finish());
        ListView list = findViewById(R.id.lvAudit);
        TextView empty = findViewById(R.id.tvAuditEmpty);
        list.setEmptyView(empty);

        FirebaseFirestore.getInstance().collection("auditLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING).limit(100).get()
                .addOnSuccessListener(qs -> {
                    List<String> rows = new ArrayList<>();
                    for (DocumentSnapshot d : qs.getDocuments()) {
                        Timestamp t = d.getTimestamp("createdAt");
                        String when = t == null ? "" : DateUtils.formatDateTime(this, t.toDate().getTime(),
                                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH);
                        rows.add(d.getString("action") + "\n" + when + "\ntarget: " + d.getString("targetUid")
                                + "\n" + (d.getString("details") == null ? "" : d.getString("details")));
                    }
                    list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, rows));
                })
                .addOnFailureListener(e -> empty.setText(R.string.err_generic));
    }
}
