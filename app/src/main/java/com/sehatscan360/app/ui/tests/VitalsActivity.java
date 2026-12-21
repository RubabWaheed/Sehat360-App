package com.sehatscan360.app.ui.tests;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ml.VitalsRules;
import com.sehatscan360.app.util.Session;

import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Manual diary for blood pressure, blood sugar, weight and sleep. Saved like scans so it syncs and shows in History. */
public class VitalsActivity extends AppCompatActivity {
    private ChipGroup chipType, chipCtx;
    private TextInputLayout tilV1, tilV2;
    private TextInputEditText etV1, etV2;
    private TextView tvResult;
    private LinearLayout list;

    private String type() {
        int id = chipType.getCheckedChipId();
        return id == R.id.vtSugar ? "sugar" : id == R.id.vtWeight ? "weight" : id == R.id.vtSleep ? "sleep" : id == R.id.vtMood ? "mood" : "bp";
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vitals);
        chipType = findViewById(R.id.chipVType);
        chipCtx = findViewById(R.id.chipCtx);
        tilV1 = findViewById(R.id.tilV1);
        tilV2 = findViewById(R.id.tilV2);
        etV1 = findViewById(R.id.etV1);
        etV2 = findViewById(R.id.etV2);
        tvResult = findViewById(R.id.tvVResult);
        list = findViewById(R.id.vList);
        findViewById(R.id.btnBackV).setOnClickListener(v -> finish());
        chipType.setOnCheckedStateChangeListener((g, ids) -> configure());
        findViewById(R.id.btnVSave).setOnClickListener(v -> save());
        configure();
    }

    private void configure() {
        String t = type();
        tvResult.setVisibility(View.GONE);
        etV1.setText("");
        etV2.setText("");
        chipCtx.setVisibility("sugar".equals(t) ? View.VISIBLE : View.GONE);
        tilV2.setVisibility("bp".equals(t) ? View.VISIBLE : View.GONE);
        tilV1.setHint(getString("bp".equals(t) ? R.string.vit_hint_sys : "sugar".equals(t) ? R.string.vit_hint_sugar
                : "weight".equals(t) ? R.string.vit_hint_weight : "mood".equals(t) ? R.string.vit_hint_mood : R.string.vit_hint_sleep));
        tilV2.setHint(R.string.vit_hint_dia);
        tilV1.setError(null);
        tilV2.setError(null);
        loadRecent();
    }

    private void save() {
        String t = type();
        tilV1.setError(null);
        tilV2.setError(null);
        try {
            JSONObject m = new JSONObject();
            VitalsRules.Result r;
            String raw1 = String.valueOf(etV1.getText()).trim().replace(',', '.');
            if (raw1.isEmpty()) { tilV1.setError(getString(R.string.vit_err)); return; }
            double v1 = Double.parseDouble(raw1);
            switch (t) {
                case "bp": {
                    String raw2 = String.valueOf(etV2.getText()).trim();
                    if (raw2.isEmpty()) { tilV2.setError(getString(R.string.vit_err)); return; }
                    int sys = (int) Math.round(v1), dia = Integer.parseInt(raw2);
                    if (!VitalsRules.validBp(sys, dia)) { tilV1.setError(getString(R.string.vit_err_bp)); return; }
                    m.put("sys", sys);
                    m.put("dia", dia);
                    r = VitalsRules.bp(sys, dia);
                    break;
                }
                case "sugar": {
                    int mg = (int) Math.round(v1);
                    if (!VitalsRules.validSugar(mg)) { tilV1.setError(getString(R.string.vit_err)); return; }
                    boolean fasting = chipCtx.getCheckedChipId() != R.id.ctxRandom;
                    m.put("mgdl", mg);
                    m.put("fasting", fasting);
                    r = VitalsRules.sugar(mg, fasting);
                    break;
                }
                case "weight":
                    if (!VitalsRules.validWeight(v1)) { tilV1.setError(getString(R.string.vit_err)); return; }
                    m.put("kg", Math.round(v1 * 10) / 10.0);
                    r = VitalsRules.weight();
                    break;
                case "mood": {
                    int mood = (int) Math.round(v1);
                    if (!VitalsRules.validMood(mood)) { tilV1.setError(getString(R.string.vit_err_mood)); return; }
                    m.put("mood", mood);
                    r = VitalsRules.mood(mood);
                    break;
                }
                default:
                    if (!VitalsRules.validSleep(v1)) { tilV1.setError(getString(R.string.vit_err)); return; }
                    m.put("hours", Math.round(v1 * 10) / 10.0);
                    r = VitalsRules.sleep(v1);
                    break;
            }
            ScanRepo.saveNew(this, t, m, r.level, 100, "");
            showResult(r);
            etV1.setText("");
            etV2.setText("");
            Toast.makeText(this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
            tvResult.postDelayed(this::loadRecent, 500); // the row is written on a background thread
        } catch (NumberFormatException e) {
            tilV1.setError(getString(R.string.vit_err));
        } catch (Exception ignored) {
            Toast.makeText(this, R.string.err_generic, Toast.LENGTH_SHORT).show();
        }
    }

    private void showResult(VitalsRules.Result r) {
        int res = getResources().getIdentifier("vit_" + r.key, "string", getPackageName());
        String msg = res == 0 ? "" : getString(res);
        if (r.urgent) msg += "\n\n" + getString(R.string.vit_urgent);
        int c = "green".equals(r.level) ? R.color.status_green : "amber".equals(r.level) ? R.color.status_amber : R.color.status_red;
        tvResult.setText(statusWord(r.level) + "\n" + msg);
        tvResult.setTextColor(getColor(c));
        tvResult.setVisibility(View.VISIBLE);
    }

    private String statusWord(String level) {
        return getString("green".equals(level) ? R.string.status_green : "amber".equals(level) ? R.string.status_amber
                : R.string.status_red).toUpperCase(Locale.getDefault());
    }

    private void loadRecent() {
        String t = type();
        android.content.Context app = getApplicationContext();
        AppDatabase.IO.execute(() -> {
            List<ScanEntity> rows = AppDatabase.get(app).scanDao().recentOfType(Session.uid(), t);
            runOnUiThread(() -> render(rows));
        });
    }

    private void render(List<ScanEntity> rows) {
        list.removeAllViews();
        if (rows.isEmpty()) {
            list.addView(line(getString(R.string.vit_none), R.color.onSurfaceText, false));
            return;
        }
        DateFormat df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        for (int i = 0; i < rows.size(); i++) {
            ScanEntity s = rows.get(i);
            String value = describe(s);
            if ("weight".equals(s.type) && i + 1 < rows.size()) {
                try {
                    double now = new JSONObject(s.metricsJson).optDouble("kg");
                    double before = new JSONObject(rows.get(i + 1).metricsJson).optDouble("kg");
                    double d = now - before;
                    if (!Double.isNaN(d)) value += String.format(Locale.US, "  (%+.1f)", d);
                } catch (Exception ignored) { }
            }
            int c = "green".equals(s.level) ? R.color.status_green : "amber".equals(s.level) ? R.color.status_amber : R.color.status_red;
            list.addView(line(df.format(new Date(s.createdAt)) + "\n" + value, c, true));
        }
    }

    private TextView line(String text, int color, boolean bold) {
        TextView tv = new TextView(this);
        float d = getResources().getDisplayMetrics().density;
        tv.setPadding((int) (16 * d), (int) (10 * d), (int) (16 * d), (int) (10 * d));
        tv.setText(text);
        tv.setTextColor(getColor(color));
        tv.setTextSize(14);
        return tv;
    }

    static String describe(ScanEntity s) {
        try {
            JSONObject m = new JSONObject(s.metricsJson);
            switch (s.type) {
                case "bp": return m.optInt("sys") + "/" + m.optInt("dia") + " mmHg";
                case "sugar": return m.optInt("mgdl") + " mg/dL" + (m.optBoolean("fasting") ? " (fasting)" : " (random)");
                case "weight": return m.optDouble("kg") + " kg";
                case "mood": return "Mood " + m.optInt("mood") + "/5";
                default: return m.optDouble("hours") + " h";
            }
        } catch (Exception e) {
            return "";
        }
    }
}
