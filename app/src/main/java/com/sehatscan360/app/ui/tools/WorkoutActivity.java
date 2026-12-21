package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.sehatscan360.app.R;

/** Guided home workout with 30 second moves and 10 second rests. Two levels: gentle and standard. */
public class WorkoutActivity extends AppCompatActivity {
    private static final int WORK_S = 30, REST_S = 10;
    private TextView tvStep, tvName, tvTimer, tvHow;
    private LinearProgressIndicator bar;
    private Button btn;
    private ChipGroup chips;
    private String[] names, how;
    private int index;
    private boolean resting, running;
    private CountDownTimer timer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_workout);
        tvStep = findViewById(R.id.tvWoStep);
        tvName = findViewById(R.id.tvWoName);
        tvTimer = findViewById(R.id.tvWoTimer);
        tvHow = findViewById(R.id.tvWoHow);
        bar = findViewById(R.id.woProgress);
        btn = findViewById(R.id.btnWoStart);
        chips = findViewById(R.id.chipWo);
        findViewById(R.id.btnBackW).setOnClickListener(v -> finish());
        btn.setOnClickListener(v -> { if (running) stop(); else begin(); });
        chips.setOnCheckedStateChangeListener((g, ids) -> { if (!running) idle(); });
        idle();
    }

    private void load() {
        boolean standard = chips.getCheckedChipId() == R.id.woStandard;
        String[] raw = getResources().getStringArray(standard ? R.array.workout_standard : R.array.workout_gentle);
        names = new String[raw.length];
        how = new String[raw.length];
        for (int i = 0; i < raw.length; i++) {
            int k = raw[i].indexOf("::");
            names[i] = raw[i].substring(0, k);
            how[i] = raw[i].substring(k + 2);
        }
    }

    private void idle() {
        load();
        index = 0;
        resting = false;
        tvStep.setText(getString(R.string.wo_total, names.length, names.length * (WORK_S + REST_S) / 60 + 1));
        tvName.setText(R.string.wo_ready);
        tvTimer.setText("");
        tvHow.setText("");
        bar.setProgress(0);
        btn.setText(R.string.wo_start);
    }

    private void begin() {
        load();
        running = true;
        index = 0;
        resting = false;
        btn.setText(R.string.wo_stop);
        runPhase();
    }

    private void stop() {
        running = false;
        if (timer != null) timer.cancel();
        idle();
    }

    private void runPhase() {
        if (!running) return;
        if (index >= names.length) {
            running = false;
            Toast.makeText(this, R.string.wo_done, Toast.LENGTH_LONG).show();
            idle();
            tvName.setText(R.string.wo_done);
            return;
        }
        final int total = resting ? REST_S : WORK_S;
        tvStep.setText(getString(R.string.wo_step, index + 1, names.length));
        tvName.setText(resting ? getString(R.string.wo_rest) : names[index]);
        tvHow.setText(resting ? getString(R.string.wo_next_up, names[index]) : how[index]);
        timer = new CountDownTimer(total * 1000L, 250) {
            @Override public void onTick(long ms) {
                tvTimer.setText(String.valueOf((ms + 999) / 1000));
                bar.setProgress((int) (100 - ms * 100 / (total * 1000L)));
            }

            @Override public void onFinish() {
                if (!resting) {
                    index++;
                    resting = index < names.length; // no rest after the last move
                } else {
                    resting = false;
                }
                runPhase();
            }
        }.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (running) stop();
    }
}
