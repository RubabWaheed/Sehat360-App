package com.sehatscan360.app.ui.admin;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/** Writes one entry to auditLogs (append only). Every admin view and action is recorded. */
final class AdminAudit {
    private AdminAudit() {}

    static void log(String action, String targetUid, String details) {
        FirebaseUser admin = FirebaseAuth.getInstance().getCurrentUser();
        if (admin == null) return;
        Map<String, Object> m = new HashMap<>();
        m.put("adminUid", admin.getUid());
        m.put("action", action);
        m.put("targetUid", targetUid == null ? "" : targetUid);
        m.put("details", details == null ? "" : details);
        m.put("createdAt", FieldValue.serverTimestamp());
        FirebaseFirestore.getInstance().collection("auditLogs").add(m);
    }
}
