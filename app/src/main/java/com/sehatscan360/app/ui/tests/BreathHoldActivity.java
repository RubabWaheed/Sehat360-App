package com.sehatscan360.app.ui.tests;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ui.scan.ScanResultDialog;

import org.json.JSONObject;

import java.util.Locale;

/** Breath hold timer. Saved as a "breathhold" scan. A comfort check, not a medical measure. */
public class BreathHoldActivity extends AppCompatActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView tvTimer;
    private Button btn;
    private boolean holding;
    private long startedAt;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!holding) return;
            tvTimer.setText(format(SystemClock.elapsedRealtime() - startedAt));
            handler.postDelayed(this, 100);
        }
    };

    static String format(long ms) {
        return String.format(Locale.US, "%.1f s", ms / 1000.0);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_breath_hold);
        tvTimer = findViewById(R.id.tvBreathTimer);
        btn = findViewById(R.id.btnTestStart);
        findViewById(R.id.btnBackTest).setOnClickListener(v -> finish());
        btn.setOnClickListener(v -> { if (holding) stop(); else start(); });
        reset();
    }

    private void reset() {
        holding = false;
        handler.removeCallbacks(tick);
        tvTimer.setText(format(0));
        btn.setText(R.string.breath_start);
    }

    private void start() {
        holding = true;
        startedAt = SystemClock.elapsedRealtime();
        btn.setText(R.string.breath_stop);
        handler.post(tick);
    }

    private void stop() {
        holding = false;
        handler.removeCallbacks(tick);
        final int seconds = (int) Math.round((SystemClock.elapsedRealtime() - startedAt) / 1000.0);
        tvTimer.setText(format(seconds * 1000L));
        btn.setText(R.string.breath_start);
        final String level = seconds >= 20 ? "green" : "amber";
        ScanResultDialog.Extras ex = new ScanResultDialog.Extras();
        ex.edges = new float[]{0, 20, 60};
        ex.colorRes = new int[]{R.color.status_amber, R.color.status_green};
        ex.value = seconds;
        ex.labelSuffix = " s";
        ex.bigCaption = getString(R.string.breath_caption);
        ex.tips = getResources().getStringArray("green".equals(level) ? R.array.tips_breath_good : R.array.tips_breath_low);
        ex.details = new String[][]{{getString(R.string.detail_seconds), seconds + " s"}};
        ScanResultDialog.show(this, seconds + " s", getString(R.string.breath_label) + " \u00b7 "
                        + getString("green".equals(level) ? R.string.status_green : R.string.status_amber),
                level, getString("green".equals(level) ? R.string.breath_msg_good : R.string.breath_msg_low, seconds),
                100, getString(R.string.breath_label) + ": " + seconds + " s", ex, new ScanResultDialog.Callback() {
                    @Override public void onSave(String note) {
                        try {
                            JSONObject m = new JSONObject();
                            m.put("seconds", seconds);
                            ScanRepo.saveNew(BreathHoldActivity.this, "breathhold", m, level, 100, note);
                            Toast.makeText(BreathHoldActivity.this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
                        } catch (Exception ignored) { }
                        finish();
                    }
                    @Override public void onRetake() { reset(); }
                });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (holding) reset();
    }
}
