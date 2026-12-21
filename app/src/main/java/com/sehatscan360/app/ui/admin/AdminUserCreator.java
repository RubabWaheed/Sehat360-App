package com.sehatscan360.app.ui.admin;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.sehatscan360.app.BuildConfig;
import com.sehatscan360.app.R;
import com.sehatscan360.app.util.AuthErrors;

import java.util.HashMap;
import java.util.Map;

/**
 * Admin "Create user". Uses a second FirebaseApp instance so creating the account does not sign
 * the admin out. The username is reserved in a transaction, exactly like normal sign-up.
 */
final class AdminUserCreator {
    interface Callback {
        void onDone();
        void onError(int msgRes);
    }

    private AdminUserCreator() {}

    static void create(Context c, String name, String userLower, String email, String pass, Callback cb) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        FirebaseApp second;
        try {
            second = FirebaseApp.getInstance("admin-create");
        } catch (IllegalStateException e) {
            FirebaseOptions o = FirebaseApp.getInstance().getOptions();
            second = FirebaseApp.initializeApp(c.getApplicationContext(), o, "admin-create");
        }
        final FirebaseAuth secAuth = FirebaseAuth.getInstance(second);

        db.collection("usernames").document(userLower).get().addOnSuccessListener(d -> {
            if (d.exists()) { cb.onError(R.string.err_username_taken); return; }
            secAuth.createUserWithEmailAndPassword(email, pass).addOnSuccessListener(r -> {
                FirebaseUser fu = r.getUser();
                if (fu == null) { cb.onError(R.string.err_generic); return; }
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
                profile.put("phone", "");
                profile.put("dob", "");
                profile.put("gender", "");
                profile.put("photoUrl", "");
                profile.put("role", "user");
                profile.put("status", "active");
                profile.put("language", "en");
                profile.put("theme", "system");
                profile.put("cloudBackup", true);
                profile.put("createdBy", "admin");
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
                    secAuth.signOut();
                    AdminAudit.log("create_user", fu.getUid(), "created @" + userLower);
                    cb.onDone();
                }).addOnFailureListener(e -> {
                    fu.delete().addOnCompleteListener(t -> secAuth.signOut());
                    boolean taken = e instanceof FirebaseFirestoreException && "USERNAME_TAKEN".equals(e.getMessage());
                    cb.onError(taken ? R.string.err_username_taken : AuthErrors.map(e));
                });
            }).addOnFailureListener(e -> cb.onError(AuthErrors.map(e)));
        }).addOnFailureListener(e -> cb.onError(AuthErrors.map(e)));
    }
}
