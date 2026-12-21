package com.sehatscan360.app.ui.tests;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ui.scan.ScanResultDialog;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Rough hearing check: six tones that start silent and slowly get louder. The user taps when they hear one.
 * The volume at the tap is the score (lower is better). Phones and headphones differ, so this is only a hint.
 */
public class HearingActivity extends AppCompatActivity {
    private static final int[] FREQ = {250, 500, 1000, 2000, 4000, 8000};
    private static final int SR = 22050;
    private static final int RAMP_MS = 8000;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView tvTone;
    private LinearProgressIndicator progress;
    private Button btnHeard, btnStart;
    private volatile boolean running, tapped;
    private volatile int toneIndex;
    private volatile float volumeAtTap;
    private Thread worker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_hearing);
        tvTone = findViewById(R.id.tvHearTone);
        progress = findViewById(R.id.hearProgress);
        btnHeard = findViewById(R.id.btnHeard);
        btnStart = findViewById(R.id.btnTestStart);
        findViewById(R.id.btnBackTest).setOnClickListener(v -> finish());
        btnStart.setOnClickListener(v -> begin());
        btnHeard.setOnClickListener(v -> tapped = true);
        resetUi();
    }

    private void resetUi() {
        running = false;
        tvTone.setText("");
        progress.setProgress(0);
        btnHeard.setEnabled(false);
        btnStart.setEnabled(true);
    }

    private void begin() {
        if (running) return;
        running = true;
        btnStart.setEnabled(false);
        btnHeard.setEnabled(true);
        final float[] result = new float[FREQ.length];   // 0..1 volume at tap, or 2 when not heard
        worker = new Thread(() -> {
            AudioTrack track = null;
            try {
                int buf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SR)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(Math.max(buf, SR / 5))
                        .setTransferMode(AudioTrack.MODE_STREAM).build();
                track.play();
                int chunk = SR / 20;                         // 50 ms
                short[] data = new short[chunk];
                for (int i = 0; i < FREQ.length && running; i++) {
                    toneIndex = i;
                    tapped = false;
                    result[i] = 2f;
                    final int shown = i;
                    ui.post(() -> tvTone.setText(getString(R.string.hear_tone, shown + 1, FREQ[shown])));
                    long total = (long) SR * RAMP_MS / 1000;
                    long done = 0;
                    double phase = 0, step = 2 * Math.PI * FREQ[i] / SR;
                    while (done < total && running && !tapped) {
                        float frac = (float) done / total;
                        float vol = frac * frac;             // slow start, so soft tones are reachable
                        for (int k = 0; k < chunk; k++) {
                            data[k] = (short) (Math.sin(phase) * vol * 0.9 * Short.MAX_VALUE);
                            phase += step;
                        }
                        track.write(data, 0, chunk);
                        done += chunk;
                        final int pct = (int) (frac * 100);
                        ui.post(() -> progress.setProgress(pct));
                    }
                    if (tapped) result[i] = (float) done / total;
                    // short silence between tones
                    java.util.Arrays.fill(data, (short) 0);
                    for (int k = 0; k < 10 && running; k++) track.write(data, 0, chunk);
                }
            } catch (Exception e) {
                running = false;
            } finally {
                if (track != null) {
                    try { track.stop(); } catch (Exception ignored) { }
                    track.release();
                }
            }
            if (!running) { ui.post(this::resetUi); return; }
            running = false;
            ui.post(() -> showResult(result));
        });
        worker.start();
    }

    /** A tone counts as heard comfortably when it was noticed before 70 percent of the volume ramp. */
    static boolean comfortable(float volumeFraction) {
        return volumeFraction <= 0.7f;
    }

    private void showResult(float[] r) {
        int heard = 0;
        String[][] rows = new String[r.length][];
        JSONArray arr = new JSONArray();
        for (int i = 0; i < r.length; i++) {
            if (comfortable(r[i])) heard++;
            rows[i] = new String[]{getString(R.string.hear_hz, FREQ[i]),
                    r[i] > 1f ? getString(R.string.hear_not_heard) : getString(R.string.hear_heard_row, Math.round(r[i] * 100))};
            try { arr.put(Math.round(r[i] * 100) / 100.0); } catch (Exception ignored) { }
        }
        final int comfortableCount = heard;
        final JSONArray thresholds = arr;
        final String level = heard >= 5 ? "green" : "amber";
        ScanResultDialog.Extras ex = new ScanResultDialog.Extras();
        ex.edges = new float[]{0, 5, 6};
        ex.colorRes = new int[]{R.color.status_amber, R.color.status_green};
        ex.value = heard;
        ex.bigCaption = getString(R.string.hear_caption);
        ex.tips = getResources().getStringArray("green".equals(level) ? R.array.tips_hear_good : R.array.tips_hear_low);
        ex.details = rows;
        ScanResultDialog.show(this, heard + " / 6", getString(R.string.hear_label) + " \u00b7 "
                        + getString("green".equals(level) ? R.string.status_green : R.string.status_amber),
                level, getString("green".equals(level) ? R.string.hear_msg_good : R.string.hear_msg_low, heard),
                100, getString(R.string.hear_label) + ": " + heard + "/6", ex, new ScanResultDialog.Callback() {
                    @Override public void onSave(String note) {
                        try {
                            JSONObject m = new JSONObject();
                            m.put("heard", comfortableCount);
                            m.put("thresholds", thresholds);
                            ScanRepo.saveNew(HearingActivity.this, "hearing", m, level, 100, note);
                            Toast.makeText(HearingActivity.this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
                        } catch (Exception ignored) { }
                        finish();
                    }
                    @Override public void onRetake() { resetUi(); }
                });
    }

    @Override
    protected void onStop() {
        super.onStop();
        running = false;      // leaving the screen stops the tones
    }
}
