package com.sehatscan360.app.ui.scan;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ml.CoughAnalyzer;
import com.sehatscan360.app.ml.CoughPatternModel;
import com.sehatscan360.app.util.Prefs;
import com.sehatscan360.app.ml.SnapshotEngine;
import com.sehatscan360.app.ml.VoiceAnalyzer;

import org.json.JSONObject;

import java.util.Locale;

/**
 * Records from the microphone and analyses it: mode "cough" (10 s) or "voice" (5 s "aaah").
 * Recording runs on its own thread; the screen only shows the level meter and countdown.
 */
public class AudioScanActivity extends AppCompatActivity {
    public static final String EXTRA_MODE = "mode";
    public static final String COUGH = "cough";
    public static final String VOICE = "voice";
    private static final int SR = 16000;

    private String mode = COUGH;
    private int seconds;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean recording, cancelled;
    private Thread worker;

    private TextView tvTitle, tvHelp, tvTime, tvLive;
    private LinearProgressIndicator meter, progress;
    private Button btnStart;

    private final ActivityResultLauncher<String> permission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) startRecording(); else showPermissionDenied();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_audio_scan);
        mode = VOICE.equals(getIntent().getStringExtra(EXTRA_MODE)) ? VOICE : COUGH;
        seconds = VOICE.equals(mode) ? 5 : 10;

        tvTitle = findViewById(R.id.tvTitle);
        tvHelp = findViewById(R.id.tvHelp);
        tvTime = findViewById(R.id.tvTime);
        tvLive = findViewById(R.id.tvLive);
        meter = findViewById(R.id.meter);
        progress = findViewById(R.id.progress);
        btnStart = findViewById(R.id.btnStart);

        tvTitle.setText(VOICE.equals(mode) ? R.string.voice_check : R.string.cough_scan);
        tvHelp.setText(VOICE.equals(mode) ? R.string.voice_help : R.string.cough_help);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnStart.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                startRecording();
            } else {
                permission.launch(Manifest.permission.RECORD_AUDIO);
            }
        });
        resetUi();
    }

    private void resetUi() {
        btnStart.setEnabled(true);
        btnStart.setText(R.string.start);
        tvTime.setText(String.format(Locale.US, "0 / %d s", seconds));
        meter.setProgress(0);
        progress.setProgress(0);
        tvLive.setVisibility(COUGH.equals(mode) ? View.VISIBLE : View.GONE);
        tvLive.setText(getString(R.string.cough_live, 0));
    }

    @Override
    protected void onStop() {
        super.onStop();
        cancelled = true;      // leaving the screen stops the recording
    }

    private void showPermissionDenied() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.mic_needed_title)
                .setMessage(R.string.mic_needed_msg)
                .setPositiveButton(R.string.open_settings, (d, w) -> {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    i.setData(Uri.fromParts("package", getPackageName(), null));
                    startActivity(i);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void startRecording() {
        if (recording) return;
        recording = true;
        cancelled = false;
        btnStart.setEnabled(false);
        btnStart.setText(R.string.recording);
        final int total = seconds * SR;
        worker = new Thread(() -> {
            AudioRecord rec = null;
            short[] pcm = new short[total];
            boolean ok = true;
            try {
                int min = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                int buf = Math.max(min, SR / 2);
                // VOICE_RECOGNITION gives the least processed sound on most phones (no auto volume);
                // fall back to the normal microphone if it is not available.
                rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SR, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, buf);
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                    rec.release();
                    rec = new AudioRecord(MediaRecorder.AudioSource.MIC, SR, AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT, buf);
                }
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException();
                rec.startRecording();
                int got = 0, chunks = 0;
                short[] chunk = new short[SR / 10];
                while (got < total && !cancelled) {
                    int n = rec.read(chunk, 0, Math.min(chunk.length, total - got));
                    if (n <= 0) { ok = false; break; }
                    System.arraycopy(chunk, 0, pcm, got, n);
                    got += n;
                    double sum = 0;
                    for (int i = 0; i < n; i++) sum += (double) chunk[i] * chunk[i];
                    double db = 20 * Math.log10(Math.sqrt(sum / n) / 32768.0 + 1e-9);
                    final int level = (int) Math.max(0, Math.min(100, (db + 70) / 60 * 100));
                    final int pct = got * 100 / total;
                    final int sec = got / SR;
                    if (COUGH.equals(mode) && ++chunks % 10 == 0 && got >= SR) {
                        // live count: analyse what has been recorded so far
                        final int live = CoughAnalyzer.analyze(java.util.Arrays.copyOf(pcm, got), SR).count;
                        ui.post(() -> tvLive.setText(getString(R.string.cough_live, live)));
                    }
                    ui.post(() -> {
                        meter.setProgress(level);
                        progress.setProgress(pct);
                        tvTime.setText(String.format(Locale.US, "%d / %d s", sec, seconds));
                    });
                }
                if (got < total) ok = false;
            } catch (Exception e) {
                ok = false;
            } finally {
                if (rec != null) {
                    try { rec.stop(); } catch (Exception ignored) { }
                    rec.release();
                }
            }
            final boolean finished = ok && !cancelled;
            recording = false;
            if (cancelled) return;
            if (!finished) {
                ui.post(() -> {
                    Toast.makeText(this, R.string.err_mic, Toast.LENGTH_LONG).show();
                    resetUi();
                });
                return;
            }
            // analysis also runs on this background thread
            if (VOICE.equals(mode)) {
                final VoiceAnalyzer.Result r = VoiceAnalyzer.analyze(pcm, SR);
                ui.post(() -> showVoice(r));
            } else {
                final CoughAnalyzer.Result r = CoughAnalyzer.analyze(pcm, SR);
                float hint = -1f;
                if (r.ok && Prefs.expCough(this)) {          // experimental, off by default
                    CoughPatternModel model = CoughPatternModel.tryLoad(this);
                    if (model != null) {
                        try { hint = model.predict(pcm, SR, r.centres); } catch (Throwable ignored) { }
                        model.close();
                    }
                }
                final float expHint = hint;
                ui.post(() -> showCough(r, expHint));
            }
        });
        worker.start();
    }

    // ------------------------------------------------------------------ results

    private void showCough(CoughAnalyzer.Result r, float expHint) {
        if (!r.ok || r.quality < 40) {
            ScanResultDialog.retry(this, R.string.cough_retry_title,
                    "no sound".equals(r.reason) ? R.string.cough_retry_nosound : R.string.cough_retry_msg, this::resetUi);
            return;
        }
        final String level = r.quality < 60 ? SnapshotEngine.NONE : r.level;
        String message = getString(R.string.cough_msg, r.count) + "\n\n" + getString(R.string.cough_note);
        if (expHint >= 0) {
            message += "\n\n" + getString(R.string.cough_exp_hint, Math.round(expHint * 100));
        }
        ScanResultDialog.Extras ex = new ScanResultDialog.Extras();
        ex.edges = new float[]{0, 6, 10, 16};
        ex.colorRes = new int[]{R.color.status_green, R.color.status_amber, R.color.status_red};
        ex.value = r.count;
        ex.bigCaption = getString(R.string.cough_caption);
        ex.tips = getResources().getStringArray("red".equals(r.level) ? R.array.tips_cough_red
                : "amber".equals(r.level) ? R.array.tips_cough_amber : R.array.tips_cough_green);
        ex.details = new String[][]{
                {getString(R.string.detail_count), String.valueOf(r.count)},
                {getString(R.string.detail_loud), getString(R.string.val_db, (int) Math.round(r.peakDb))},
                {getString(R.string.detail_len), getString(R.string.val_ms, (int) Math.round(r.avgDurMs))}};
        ScanResultDialog.show(this, String.valueOf(r.count), getString(R.string.cough_label)
                        + " · " + getString(SnapshotEngine.statusWordRes(level)), level, message, (int) Math.round(r.quality),
                getString(R.string.share_cough, r.count), ex, new ScanResultDialog.Callback() {
                    @Override public void onSave(String note) {
                        try {
                            JSONObject m = new JSONObject();
                            m.put("count", r.count);
                            m.put("peakDb", Math.round(r.peakDb));
                            m.put("avgDurMs", Math.round(r.avgDurMs));
                            if (expHint >= 0) m.put("expUnusualP", Math.round(expHint * 1000) / 1000.0);
                            ScanRepo.saveNew(AudioScanActivity.this, "cough", m, level, (int) Math.round(r.quality), note);
                            Toast.makeText(AudioScanActivity.this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
                        } catch (Exception ignored) { }
                        finish();
                    }
                    @Override public void onRetake() { resetUi(); }
                });
    }

    private void showVoice(VoiceAnalyzer.Result r) {
        if (!r.ok || r.quality < 40) {
            ScanResultDialog.retry(this, R.string.voice_retry_title, R.string.voice_retry_msg, this::resetUi);
            return;
        }
        final String level = r.quality < 60 ? SnapshotEngine.NONE : r.level;
        int clarityPct = (int) Math.round(r.clarity * 100);
        String message = getString("green".equals(r.level) ? R.string.voice_msg_green : R.string.voice_msg_amber,
                (int) Math.round(r.meanPitchHz), clarityPct) + "\n\n" + getString(R.string.voice_note);
        ScanResultDialog.Extras ex = new ScanResultDialog.Extras();
        ex.edges = new float[]{0, 80, 100};
        ex.colorRes = new int[]{R.color.status_amber, R.color.status_green};
        ex.value = clarityPct;
        ex.labelSuffix = "%";
        ex.bigCaption = getString(R.string.voice_caption);
        ex.tips = getResources().getStringArray("green".equals(r.level) ? R.array.tips_voice_green : R.array.tips_voice_amber);
        ex.details = new String[][]{
                {getString(R.string.detail_clarity), getString(R.string.val_pct, clarityPct)},
                {getString(R.string.detail_pitch), getString(R.string.val_hz, (int) Math.round(r.meanPitchHz))},
                {getString(R.string.detail_steady), getString(R.string.val_pct1, r.pitchVarPct)}};
        ScanResultDialog.show(this, clarityPct + "%", getString(R.string.voice_label)
                        + " · " + getString(SnapshotEngine.statusWordRes(level)), level, message, (int) Math.round(r.quality),
                getString(R.string.share_voice, clarityPct), ex, new ScanResultDialog.Callback() {
                    @Override public void onSave(String note) {
                        try {
                            JSONObject m = new JSONObject();
                            m.put("pitchHz", Math.round(r.meanPitchHz));
                            m.put("clarity", Math.round(r.clarity * 100) / 100.0);
                            m.put("pitchVarPct", Math.round(r.pitchVarPct * 10) / 10.0);
                            ScanRepo.saveNew(AudioScanActivity.this, "voice", m, level, (int) Math.round(r.quality), note);
                            Toast.makeText(AudioScanActivity.this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
                        } catch (Exception ignored) { }
                        finish();
                    }
                    @Override public void onRetake() { resetUi(); }
                });
    }
}
