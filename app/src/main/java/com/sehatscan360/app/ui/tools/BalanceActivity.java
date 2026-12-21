package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.CardUi;

/** One-leg balance test with a stopwatch. Compare with typical times for your age. Screening only. */
public class BalanceActivity extends AppCompatActivity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView clock;
    private android.widget.Button btn;
    private ChipGroup age;
    private LinearLayout out;
    private boolean running, counting;
    private long t0;
    private Runnable tick;

    /** Typical eyes-open one-leg stance seconds by age band (research averages, rounded). */
    static final int[] TYPICAL = {43, 40, 37, 27, 15};
    static final String[] BANDS = {"18 to 39", "40 to 49", "50 to 59", "60 to 69", "70 or more"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvCTitle)).setText(R.string.bal_title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(R.string.bal_intro);
        LinearLayout root = findViewById(R.id.cContent);
        CardUi.card(this, root, getString(R.string.bal_safe), getString(R.string.bal_safe_b), R.color.status_amber);
        CardUi.sectionLabel(this, root, getString(R.string.bal_age));
        age = new ChipGroup(this);
        age.setSingleSelection(true);
        age.setSelectionRequired(true);
        for (int i = 0; i < BANDS.length; i++) {
            Chip c = new Chip(this);
            c.setText(BANDS[i]);
            c.setCheckable(true);
            c.setId(4000 + i);
            age.addView(c);
            if (i == 0) c.setChecked(true);
        }
        root.addView(age);
        clock = CardUi.text(this, root, "0.0 s", 48, true, com.google.android.material.R.attr.colorPrimary, false);
        clock.setGravity(Gravity.CENTER);
        clock.setPadding(0, CardUi.dp(this, 28), 0, CardUi.dp(this, 28));
        btn = CardUi.button(this, root, getString(R.string.bal_start), false);
        out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        root.addView(out);
        btn.setOnClickListener(v -> {
            if (running) stop(); else if (!counting) countdown();
        });
    }

    private void countdown() {
        counting = true;
        out.removeAllViews();
        btn.setEnabled(false);
        final int[] n = {5};
        Runnable r = new Runnable() {
            @Override public void run() {
                if (n[0] > 0) {
                    clock.setText(getString(R.string.bal_ready, n[0]--));
                    h.postDelayed(this, 1000);
                } else {
                    counting = false;
                    running = true;
                    t0 = SystemClock.elapsedRealtime();
                    btn.setText(R.string.bal_stop);
                    btn.setEnabled(true);
                    tick = new Runnable() {
                        @Override public void run() {
                            clock.setText(String.format(java.util.Locale.US, "%.1f s", (SystemClock.elapsedRealtime() - t0) / 1000.0));
                            if (running) h.postDelayed(this, 100);
                        }
                    };
                    tick.run();
                }
            }
        };
        r.run();
    }

    private void stop() {
        running = false;
        double s = (SystemClock.elapsedRealtime() - t0) / 1000.0;
        btn.setText(R.string.bal_start);
        clock.setText(String.format(java.util.Locale.US, "%.1f s", s));
        int idx = Math.max(0, Math.min(4, age.getCheckedChipId() - 4000));
        int typ = TYPICAL[idx];
        int col;
        String head, body;
        if (s < 5) { col = R.color.status_red; head = getString(R.string.bal_low); body = getString(R.string.bal_low_b, typ); }
        else if (s < typ * 0.6) { col = R.color.status_amber; head = getString(R.string.bal_mid); body = getString(R.string.bal_mid_b, typ); }
        else { col = R.color.status_green; head = getString(R.string.bal_good); body = getString(R.string.bal_good_b, typ); }
        out.removeAllViews();
        CardUi.card(this, out, head, body, col);
        CardUi.card(this, out, getString(R.string.bal_improve), getString(R.string.bal_improve_b), 0);
    }

    @Override
    protected void onDestroy() {
        running = false;
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
