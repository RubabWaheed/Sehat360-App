package com.sehatscan360.app.util;

import com.sehatscan360.app.R;

import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/** Form rules from the spec. Each method returns a string resource id with the error, or 0 if OK. */
public final class Validators {
    private static final Set<String> RESERVED = new HashSet<>(
            Arrays.asList("admin", "sehatadmin", "support", "root", "system"));
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");

    private Validators() {}

    public static int fullName(String s) {
        if (s == null || !s.trim().matches("[\\p{L} .\\-]{2,50}")) return R.string.err_name;
        return 0;
    }

    /** Pass the username already lower-cased. */
    public static int username(String lower) {
        if (lower == null || !lower.matches("^[a-z][a-z0-9._]{2,19}$")) return R.string.err_username_format;
        if (RESERVED.contains(lower)) return R.string.err_username_reserved;
        return 0;
    }

    public static int email(String s) {
        if (s == null || !EMAIL.matcher(s.trim()).matches()) return R.string.err_email;
        return 0;
    }

    public static int password(String s) {
        if (s == null || s.length() < 8) return R.string.err_password;
        boolean up = false, low = false, dig = false;
        for (char ch : s.toCharArray()) {
            if (Character.isUpperCase(ch)) up = true;
            else if (Character.isLowerCase(ch)) low = true;
            else if (Character.isDigit(ch)) dig = true;
        }
        return (up && low && dig) ? 0 : R.string.err_password;
    }

    /** 0 to 5 score for the strength meter. */
    public static int passwordStrength(String s) {
        if (s == null) return 0;
        int score = 0;
        boolean up = false, low = false, dig = false, sym = false;
        if (s.length() >= 8) score++;
        for (char ch : s.toCharArray()) {
            if (Character.isUpperCase(ch)) up = true;
            else if (Character.isLowerCase(ch)) low = true;
            else if (Character.isDigit(ch)) dig = true;
            else sym = true;
        }
        return score + (up ? 1 : 0) + (low ? 1 : 0) + (dig ? 1 : 0) + (sym ? 1 : 0);
    }

    public static int confirm(String a, String b) {
        return (a != null && a.equals(b)) ? 0 : R.string.err_confirm;
    }

    public static int phoneOptional(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        return s.trim().matches("^\\+?[0-9]{10,15}$") ? 0 : R.string.err_phone;
    }

    /** User must be in the past and at least 13 years old. */
    public static int dob(Calendar dob) {
        if (dob == null) return R.string.err_dob_required;
        Calendar now = Calendar.getInstance();
        if (!dob.before(now)) return R.string.err_dob_future;
        Calendar limit = Calendar.getInstance();
        limit.add(Calendar.YEAR, -13);
        return dob.after(limit) ? R.string.err_age : 0;
    }
}
