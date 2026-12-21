package com.sehatscan360.app.util;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public final class Session {
    public static final String GUEST = "guest";

    private Session() {}

    /** The signed-in user's id, or "guest" for the local-only profile. */
    public static String uid() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        return u != null ? u.getUid() : GUEST;
    }

    public static boolean isSignedIn() { return FirebaseAuth.getInstance().getCurrentUser() != null; }
}
