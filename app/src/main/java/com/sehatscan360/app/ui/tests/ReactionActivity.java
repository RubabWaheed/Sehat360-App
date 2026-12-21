package com.sehatscan360.app.ui.tests;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.sehatscan360.app.R;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ui.common.ResultUi;
import com.sehatscan360.app.ui.scan.ScanResultDialog;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Reaction time: five rounds, tap when the box turns green. Saved as a "reaction" scan. */
public class ReactionActivity extends AppCompatActivity {
    private static final int ROUNDS = 5;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final List<Integer> times = new ArrayList<>();
    private View box;
    private TextView tvBox, tvRound;
    private Button btnStart;
    private boolean running, waiting, ready;
    private long greenAt;

    private final Runnable turnGreen = () -> {
        if (!waiting) return;
        waiting = false;
        ready = true;
        paint(R.color.status_green, getString(R.string.react_tap));
        greenAt = SystemClock.elapsedRealtime();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reaction);
        box = findViewById(R.id.reactBox);
        tvBox = findViewById(R.id.tvReactBox);
        tvRound = findViewById(R.id.tvRound);
        btnStart = findViewById(R.id.btnTestStart);
        findViewById(R.id.btnBackTest).setOnClickListener(v -> finish());
        btnStart.setOnClickListener(v -> begin());
        box.setOnClickListener(v -> onBoxTap());
        reset();
    }

    private void reset() {
        handler.removeCallbacksAndMessages(null);
        running = waiting = ready = false;
        times.clear();
        btnStart.setVisibility(View.VISIBLE);
        tvRound.setText("");
        paint(R.color.primary, getString(R.string.react_ready));
    }

    private void paint(int colorRes, String text) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(ResultUi.dp(this, 24));
        bg.setColor(ContextCompat.getColor(this, colorRes));
        box.setBackground(bg);
        tvBox.setText(text);
    }

    private void begin() {
        times.clear();
        running = true;
        btnStart.setVisibility(View.GONE);
        nextRound();
    }

    private void nextRound() {
        if (!running) return;
        tvRound.setText(getString(R.string.react_round, times.size() + 1, ROUNDS));
        waiting = true;
        ready = false;
        paint(R.color.status_red, getString(R.string.react_wait));
        handler.postDelayed(turnGreen, 1500 + random.nextInt(2500));
    }

    private void onBoxTap() {
        if (!running) return;
        if (waiting) {                       // tapped before green
            handler.removeCallbacks(turnGreen);
            waiting = false;
            paint(R.color.status_amber, getString(R.string.react_early));
            handler.postDelayed(this::nextRound, 1300);
        } else if (ready) {
            ready = false;
            int ms = (int) (SystemClock.elapsedRealtime() - greenAt);
            times.add(ms);
            paint(R.color.primary, getString(R.string.react_ms, ms));
            if (times.size() >= ROUNDS) handler.postDelayed(this::finishTest, 900);
            else handler.postDelayed(this::nextRound, 1000);
        }
    }

    /** Average, best and level for the given reaction times (pure, easy to test). */
    static int average(List<Integer> t) {
        if (t.isEmpty()) return 0;
        long sum = 0;
        for (int v : t) sum += v;
        return (int) (sum / t.size());
    }

    private void finishTest() {
        running = false;
        final int avg = average(times);
        int best = Integer.MAX_VALUE;
        for (int v : times) best = Math.min(best, v);
        final int bestMs = best;
        final String level = avg <= 300 ? "green" : "amber";
        ScanResultDialog.Extras ex = new ScanResultDialog.Extras();
        ex.edges = new float[]{100, 300, 700};
        ex.colorRes = new int[]{R.color.status_green, R.color.status_amber};
        ex.value = avg;
        ex.labelSuffix = " ms";
        ex.bigCaption = getString(R.string.react_caption);
        ex.tips = getResources().getStringArray("green".equals(level) ? R.array.tips_react_good : R.array.tips_react_slow);
        ex.details = new String[][]{
                {getString(R.string.detail_avg), getString(R.string.react_ms, avg)},
                {getString(R.string.detail_best), getString(R.string.react_ms, bestMs)},
                {getString(R.string.detail_rounds), String.valueOf(times.size())}};
        ScanResultDialog.show(this, avg + " ms", getString(R.string.react_label) + " \u00b7 "
                        + getString("green".equals(level) ? R.string.status_green : R.string.status_amber),
                level, getString("green".equals(level) ? R.string.react_msg_good : R.string.react_msg_slow, avg),
                100, getString(R.string.react_label) + ": " + avg + " ms", ex, new ScanResultDialog.Callback() {
                    @Override public void onSave(String note) {
                        try {
                            JSONObject m = new JSONObject();
                            m.put("avgMs", avg);
                            m.put("bestMs", bestMs);
                            m.put("rounds", times.size());
                            ScanRepo.saveNew(ReactionActivity.this, "reaction", m, level, 100, note);
                            Toast.makeText(ReactionActivity.this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
                        } catch (Exception ignored) { }
                        finish();
                    }
                    @Override public void onRetake() { reset(); }
                });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (running) reset();
    }
}
