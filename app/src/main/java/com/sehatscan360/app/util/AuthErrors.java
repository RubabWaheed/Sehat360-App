package com.sehatscan360.app.util;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthException;
import com.sehatscan360.app.R;

/** Maps Firebase error codes to friendly messages (section 6 of the brief). */
public final class AuthErrors {
    private AuthErrors() {}

    public static int map(Exception e) {
        if (e instanceof FirebaseNetworkException) return R.string.err_network;
        if (e instanceof FirebaseTooManyRequestsException) return R.string.err_too_many;
        if (e instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) e).getErrorCode();
            if (code == null) return R.string.err_generic;
            switch (code) {
                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                    return R.string.err_bad_login;
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return R.string.err_email_in_use;
                case "ERROR_WEAK_PASSWORD":
                    return R.string.err_weak_password;
                case "ERROR_INVALID_EMAIL":
                    return R.string.err_email;
                case "ERROR_USER_DISABLED":
                    return R.string.err_disabled;
                case "ERROR_TOO_MANY_REQUESTS":
                    return R.string.err_too_many;
                case "ERROR_REQUIRES_RECENT_LOGIN":
                    return R.string.err_recent_login;
                case "ERROR_NETWORK_REQUEST_FAILED":
                    return R.string.err_network;
                default:
                    return R.string.err_generic;
            }
        }
        return R.string.err_generic;
    }
}
