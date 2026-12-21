package com.sehatscan360.app.ui.snapshot;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.android.material.card.MaterialCardView;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.data.repo.VerdictBuilder;
import com.sehatscan360.app.ml.SnapshotEngine;
import com.sehatscan360.app.ml.VerdictEngine;
import com.sehatscan360.app.report.ReportPdf;
import com.sehatscan360.app.ui.common.ScanAdapter;
import com.sehatscan360.app.ui.common.VerdictText;
import com.sehatscan360.app.ui.scan.ScanHubActivity;
import com.sehatscan360.app.ui.scan.ScanTiles;
import com.sehatscan360.app.util.Prefs;
import com.sehatscan360.app.util.Session;
import com.sehatscan360.app.util.Thresholds;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The clear verdict: one answer (good / keep an eye / see a doctor), the reasons, what to do next,
 * today's scans, an emergency call button when needed, and a PDF report to share.
 */
public class HealthSnapshotActivity extends AppCompatActivity {
    private Thresholds th;
    private List<ScanEntity> all = new ArrayList<>();
    private VerdictBuilder.Built built;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_snapshot);
        th = Thresholds.load(this);
        findViewById(R.id.btnBackSnap).setOnClickListener(v -> finish());
        findViewById(R.id.btnMoreScans).setOnClickListener(v ->
                startActivity(new Intent(this, ScanHubActivity.class)));
        findViewById(R.id.btnReport).setOnClickListener(v -> makeReport());
        findViewById(R.id.btnCall).setOnClickListener(v -> startActivity(
                new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + getString(R.string.emergency_number)))));

        AppDatabase.get(this).scanDao().observe(Session.uid()).observe(this, list -> {
            all = list == null ? new ArrayList<>() : list;
            render();
        });
    }

    private void render() {
        built = VerdictBuilder.build(all, th);
        VerdictEngine.Verdict v = built.verdict;
        int color = ContextCompat.getColor(this, ScanAdapter.colorFor(v.level));

        MaterialCardView card = findViewById(R.id.cardVerdict);
        card.setStrokeColor(color);
        ImageView iv = findViewById(R.id.ivVerdict);
        iv.setImageResource(ScanAdapter.iconFor(v.level));
        iv.setColorFilter(color);
        TextView tv = findViewById(R.id.tvVerdict);
        tv.setText(VerdictText.headlineRes(v.level));
        tv.setTextColor(color);
        ((TextView) findViewById(R.id.tvVerdictSub)).setText(v.used == 0
                ? getString(R.string.verdict_none_sub)
                : getString(R.string.verdict_sub, v.used, v.confidence));

        LayoutInflater inf = LayoutInflater.from(this);
        LinearLayout reasons = findViewById(R.id.boxReasons);
        reasons.removeAllViews();
        for (VerdictEngine.Reason r : v.reasons) {
            View row = inf.inflate(R.layout.item_reason, reasons, false);
            ImageView ic = row.findViewById(R.id.rIcon);
            ic.setImageResource(ScanAdapter.iconFor(r.level));
            ic.setColorFilter(ContextCompat.getColor(this, ScanAdapter.colorFor(r.level)));
            ((TextView) row.findViewById(R.id.rText)).setText(VerdictText.reason(this, r));
            reasons.addView(row);
        }
        if (v.reasons.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(R.string.s_take_first_scan);
            none.setPadding(0, 16, 0, 0);
            reasons.addView(none);
        }

        LinearLayout steps = findViewById(R.id.boxSteps);
        steps.removeAllViews();
        int n = 1;
        for (String s : v.steps) {
            TextView t = new TextView(this);
            t.setText(n++ + ". " + VerdictText.step(this, s));
            t.setTextColor(ContextCompat.getColor(this, R.color.onSurfaceText));
            t.setTextSize(15);
            t.setPadding(0, 12, 0, 0);
            steps.addView(t);
        }

        findViewById(R.id.btnCall).setVisibility(
                v.emergency || "red".equals(v.level) ? View.VISIBLE : View.GONE);

        GridLayout grid = findViewById(R.id.gridMetrics);
        grid.removeAllViews();
        int idx = 0;
        for (String type : VerdictEngine.TYPES) {
            ScanEntity s = built.latest.get(type);
            grid.addView(metricCard(inf, grid, type, s, idx++));
        }
        TextView miss = findViewById(R.id.tvMissing);
        if (v.used > 0 && !v.missing.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (String m : v.missing) sb.append(sb.length() == 0 ? "" : ", ").append(VerdictText.typeName(this, m));
            miss.setText(getString(R.string.not_scanned_today, sb.toString()));
        } else {
            miss.setText("");
        }
    }

    private View metricCard(LayoutInflater inf, GridLayout grid, String type, ScanEntity s, int index) {
        View card = inf.inflate(R.layout.item_metric, grid, false);
        int icon = "cough".equals(type) ? R.drawable.ic_cough : "eyelid".equals(type) ? R.drawable.ic_eye
                : "voice".equals(type) ? R.drawable.ic_mic : R.drawable.ic_heart;
        ((ImageView) card.findViewById(R.id.mIcon)).setImageResource(icon);
        ((TextView) card.findViewById(R.id.mName)).setText(VerdictText.typeName(this, type));
        TextView value = card.findViewById(R.id.mValue), status = card.findViewById(R.id.mStatus);
        if (s == null) {
            value.setText("—");
            status.setText(R.string.tap_to_scan);
            status.setTextColor(ContextCompat.getColor(this, R.color.outline));
        } else {
            value.setText(valueText(type, s));
            status.setText(SnapshotEngine.statusWordRes(s.level));
            status.setTextColor(ContextCompat.getColor(this, ScanAdapter.colorFor(s.level)));
        }
        card.setOnClickListener(x -> startActivity(ScanTiles.intentFor(this, type)));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(index / 2), GridLayout.spec(index % 2, 1f));
        lp.width = 0;
        int m = (int) (6 * getResources().getDisplayMetrics().density);
        lp.setMargins(m, m, m, m);
        card.setLayoutParams(lp);
        return card;
    }

    private String valueText(String type, ScanEntity s) {
        try {
            org.json.JSONObject m = new org.json.JSONObject(s.metricsJson);
            switch (type) {
                case "heart": return getString(R.string.value_bpm, (int) Math.round(m.optDouble("bpm", 0)));
                case "cough": return getString(R.string.value_coughs, m.optInt("count", 0));
                case "eyelid": return getString(R.string.value_percent, (int) Math.round(m.optDouble("redShare", 0) * 100));
                default: return getString(R.string.value_percent, (int) Math.round(m.optDouble("clarity", 0) * 100));
            }
        } catch (Exception e) {
            return "—";
        }
    }

    private void makeReport() {
        if (built == null) return;
        final Button b = findViewById(R.id.btnReport);
        b.setEnabled(false);
        final VerdictBuilder.Built snapshot = built;
        final List<ScanEntity> recent = new ArrayList<>(all);
        final String name = Prefs.str(this, "name");
        AppDatabase.IO.execute(() -> {
            try {
                File f = ReportPdf.create(this, name, snapshot, recent);
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
                runOnUiThread(() -> {
                    b.setEnabled(true);
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("application/pdf");
                    i.putExtra(Intent.EXTRA_STREAM, uri);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(i, getString(R.string.download_report)));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    b.setEnabled(true);
                    Toast.makeText(this, R.string.err_report, Toast.LENGTH_LONG).show();
                });
            }
        });
    }
}
