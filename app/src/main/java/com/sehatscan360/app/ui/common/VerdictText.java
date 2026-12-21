package com.sehatscan360.app.ui.common;

import android.content.Context;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.VerdictEngine;

/** Plain-language sentences for the verdict (kept out of the engine so it stays testable). */
public final class VerdictText {
    private VerdictText() {}

    public static int headlineRes(String level) {
        if ("green".equals(level)) return R.string.verdict_green;
        if ("amber".equals(level)) return R.string.verdict_amber;
        if ("red".equals(level)) return R.string.verdict_red;
        return R.string.verdict_none;
    }

    public static String typeName(Context c, String type) {
        switch (type) {
            case "cough": return c.getString(R.string.cough_scan);
            case "eyelid": return c.getString(R.string.eyelid_scan);
            case "voice": return c.getString(R.string.voice_check);
            default: return c.getString(R.string.heart_rate_scan);
        }
    }

    public static String reason(Context c, VerdictEngine.Reason r) {
        int v = (int) Math.round(r.value);
        switch (r.code) {
            case "heart_ok": return c.getString(R.string.r_heart_ok, v);
            case "heart_high": return c.getString(R.string.r_heart_high, v);
            case "heart_low": return c.getString(R.string.r_heart_low, v);
            case "heart_very_high": return c.getString(R.string.r_heart_very_high, v);
            case "heart_very_low": return c.getString(R.string.r_heart_very_low, v);
            case "chest_pain": return c.getString(R.string.r_chest_pain);
            case "cough_ok": return c.getString(R.string.r_cough_ok, v);
            case "cough_many": return c.getString(R.string.r_cough_many, v);
            case "cough_severe": return c.getString(R.string.r_cough_severe, v);
            case "eyelid_ok": return c.getString(R.string.r_eyelid_ok);
            case "eyelid_pale": return c.getString(R.string.r_eyelid_pale, v);
            case "voice_ok": return c.getString(R.string.r_voice_ok);
            case "voice_rough": return c.getString(R.string.r_voice_rough);
            case "trend_up": return c.getString(R.string.r_trend_up, v);
            case "trend_down": return c.getString(R.string.r_trend_down, v);
            default: return r.code;
        }
    }

    public static String step(Context c, String code) {
        switch (code) {
            case "take_first_scan": return c.getString(R.string.s_take_first_scan);
            case "call_now": return c.getString(R.string.s_call_now);
            case "see_doctor": return c.getString(R.string.s_see_doctor);
            case "emergency_if_severe": return c.getString(R.string.s_emergency_if_severe);
            case "rest_retake": return c.getString(R.string.s_rest_retake);
            case "doctor_if_persist": return c.getString(R.string.s_doctor_if_persist);
            case "keep_routine": return c.getString(R.string.s_keep_routine);
            case "check_trend": return c.getString(R.string.s_check_trend);
            case "cough_two_weeks": return c.getString(R.string.s_cough_two_weeks);
            case "eyelid_daylight": return c.getString(R.string.s_eyelid_daylight);
            case "voice_rest": return c.getString(R.string.s_voice_rest);
            case "scan_more": return c.getString(R.string.s_scan_more);
            default: return code;
        }
    }
}
