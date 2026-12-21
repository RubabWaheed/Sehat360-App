package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;

/** Guided calm breathing: in 4 s, hold 4 s, out 6 s. Pure UI, no sensors. */
public class BreathingActivity extends AppCompatActivity {
    private static final float BIG = 1.0f, SMALL = 0.55f;
    private static final int[] LABELS = {R.string.breathe_in, R.string.breathe_hold, R.string.breathe_out};
    private static final long[] MS = {4000, 4000, 6000};
    private static final float[] SCALE_TO = {BIG, BIG, SMALL};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private View circle;
    private TextView tvPhase, tvCycles;
    private Button btn;
    private boolean running;
    private int phase, cycles;

    private final Runnable step = new Runnable() {
        @Override public void run() {
            if (!running) return;
            tvPhase.setText(LABELS[phase]);
            circle.animate().scaleX(SCALE_TO[phase]).scaleY(SCALE_TO[phase])
                    .setDuration(MS[phase]).start();
            long wait = MS[phase];
            phase++;
            if (phase >= LABELS.length) { phase = 0; cycles++; tvCycles.setText(getString(R.string.breathe_cycles, cycles)); }
            handler.postDelayed(this, wait);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_breathing);
        circle = findViewById(R.id.breathCircle);
        tvPhase = findViewById(R.id.tvBreathPhase);
        tvCycles = findViewById(R.id.tvBreathCycles);
        btn = findViewById(R.id.btnBreathToggle);
        circle.setScaleX(SMALL);
        circle.setScaleY(SMALL);
        findViewById(R.id.btnBackBreath).setOnClickListener(v -> finish());
        btn.setOnClickListener(v -> { if (running) stop(); else start(); });
    }

    private void start() {
        running = true;
        phase = 0;
        cycles = 0;
        tvCycles.setText(getString(R.string.breathe_cycles, 0));
        btn.setText(R.string.breathe_stop);
        tvPhase.setTextSize(22);
        handler.post(step);
    }

    private void stop() {
        running = false;
        handler.removeCallbacks(step);
        circle.animate().cancel();
        circle.animate().scaleX(SMALL).scaleY(SMALL).setDuration(400).start();
        tvPhase.setText(cycles > 0 ? R.string.breathe_done_tip : R.string.breathe_ready);
        tvPhase.setTextSize(cycles > 0 ? 14 : 22);
        btn.setText(R.string.start);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (running) stop();
    }
}
