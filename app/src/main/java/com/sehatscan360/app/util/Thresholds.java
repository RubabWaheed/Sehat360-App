package com.sehatscan360.app.util;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Tunable numbers, read from assets/config/thresholds.json so they can change without code edits. */
public class Thresholds {
    public int hrGreenMin = 60, hrGreenMax = 100, hrAmberMin = 50, hrAmberMax = 120;
    public int minQuality = 60;
    public int fingerRedMin = 150, fingerGreenMax = 110;
    public double fingerRatioMin = 2.0;
    public int warmupSeconds = 3, scanSeconds = 25;

    public static Thresholds load(Context c) {
        Thresholds t = new Thresholds();
        try (InputStream is = c.getAssets().open("config/thresholds.json")) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            JSONObject o = new JSONObject(bos.toString("UTF-8"));
            t.hrGreenMin = o.optInt("hrGreenMin", t.hrGreenMin);
            t.hrGreenMax = o.optInt("hrGreenMax", t.hrGreenMax);
            t.hrAmberMin = o.optInt("hrAmberMin", t.hrAmberMin);
            t.hrAmberMax = o.optInt("hrAmberMax", t.hrAmberMax);
            t.minQuality = o.optInt("minQuality", t.minQuality);
            t.fingerRedMin = o.optInt("fingerRedMin", t.fingerRedMin);
            t.fingerGreenMax = o.optInt("fingerGreenMax", t.fingerGreenMax);
            t.fingerRatioMin = o.optDouble("fingerRatioMin", t.fingerRatioMin);
            t.warmupSeconds = o.optInt("warmupSeconds", t.warmupSeconds);
            t.scanSeconds = o.optInt("scanSeconds", t.scanSeconds);
        } catch (Exception ignored) {
            // defaults above are used if the file is missing
        }
        return t;
    }
}
