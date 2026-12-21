package com.sehatscan360.app.data.remote;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;

import java.util.concurrent.TimeUnit;

/**
 * Deletes everything a user owns in Firestore: sub-collections, the username reservation
 * and the profile document. Used by "Delete my account" (section 11.6) and by the admin
 * "Delete account" (section 11.7, Way A). BLOCKING: call it from a background thread only.
 */
public final class AccountCleaner {
    private static final String[] SUBS = {
            "scans", "familyProfiles", "reminders", "saved", "reports", "notifications", "consents"};

    private AccountCleaner() {}

    private static <T> T await(Task<T> t) throws Exception {
        return Tasks.await(t, 30, TimeUnit.SECONDS);
    }

    public static void deleteAllData(String uid, String usernameLower) throws Exception {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference userRef = db.collection("users").document(uid);
        for (String sub : SUBS) {
            CollectionReference col = userRef.collection(sub);
            while (true) {
                QuerySnapshot qs = await(col.limit(300).get(Source.SERVER));
                if (qs.isEmpty()) break;
                WriteBatch batch = db.batch();
                for (DocumentSnapshot d : qs.getDocuments()) batch.delete(d.getReference());
                await(batch.commit());
            }
        }
        if (usernameLower != null && !usernameLower.isEmpty()) {
            await(db.collection("usernames").document(usernameLower).delete());
        }
        await(userRef.delete());
    }
}
