package com.sehatscan360.app.ui.scan;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CaptureRequest;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Size;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Switch;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.camera2.interop.Camera2CameraControl;
import androidx.camera.camera2.interop.CaptureRequestOptions;
import androidx.camera.camera2.interop.ExperimentalCamera2Interop;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.common.util.concurrent.ListenableFuture;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ui.common.ResultUi;
import com.sehatscan360.app.ui.common.ZoneBarView;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.ml.HeartRateProcessor;
import com.sehatscan360.app.ml.SnapshotEngine;
import com.sehatscan360.app.ui.common.WaveformView;
import com.sehatscan360.app.util.Session;
import com.sehatscan360.app.util.Thresholds;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Heart-rate scan. The fingertip covers the camera and flash. Every frame gives a mean red
 * value; HeartRateProcessor turns 25 seconds of those values into BPM (section 10.1).
 * Camera frames are handled on a background thread, never on the UI thread.
 */
public class HeartScanActivity extends AppCompatActivity {
    private static final int WAVE_POINTS = 150;

    private Thresholds th;
    private ProcessCameraProvider provider;
    private Camera camera;
    private final ExecutorService camExec = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private TextView tvBpm, tvStatus;
    private CircularProgressIndicator progress;
    private WaveformView wave;
    private View ring;
    private ImageButton btnTorch;
    private boolean torchOn = true;

    // state touched only by the camera thread
    private boolean active, done, exposureLocked;
    private long startMs, lastSeenMs, lastLiveMs;
    private final List<Double> times = new ArrayList<>();
    private final List<Double> reds = new ArrayList<>();
    private final List<Double> greens = new ArrayList<>();
    private final float[] waveBuf = new float[WAVE_POINTS];
    private int waveCount;
    private volatile int liveBpm;
    private boolean resultShowing; // do not restart the camera while a result dialog is open

    private final ActivityResultLauncher<String> permission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) bindCamera(); else showPermissionDenied();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_heart_scan);
        th = Thresholds.load(this);
        tvBpm = findViewById(R.id.tvBpm);
        tvStatus = findViewById(R.id.tvStatus);
        progress = findViewById(R.id.progress);
        wave = findViewById(R.id.wave);
        ring = findViewById(R.id.ring);
        btnTorch = findViewById(R.id.btnTorch);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCancel).setOnClickListener(v -> finish());
        btnTorch.setOnClickListener(v -> {
            torchOn = !torchOn;
            if (camera != null) camera.getCameraControl().enableTorch(torchOn);
            btnTorch.setAlpha(torchOn ? 1f : 0.4f);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            Toast.makeText(this, R.string.no_camera, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        if (resultShowing) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            bindCamera();
        } else {
            permission.launch(Manifest.permission.CAMERA);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopCamera();
        ui.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onDestroy() {
        camExec.shutdown();
        super.onDestroy();
    }

    private void showPermissionDenied() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.camera_needed_title)
                .setMessage(R.string.camera_needed_msg)
                .setPositiveButton(R.string.open_settings, (d, w) -> {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    i.setData(Uri.fromParts("package", getPackageName(), null));
                    startActivity(i);
                })
                .setNegativeButton(R.string.cancel, (d, w) -> finish())
                .setOnCancelListener(d -> finish())
                .show();
    }

    // ---------------------------------------------------------------- camera

    private void resetState() {
        active = false;
        done = false;
        exposureLocked = false;
        times.clear();
        reds.clear();
        greens.clear();
        waveCount = 0;
        liveBpm = 0;
        lastLiveMs = 0;
        ui.post(() -> {
            tvBpm.setText(R.string.bpm_placeholder);
            tvStatus.setText(R.string.status_place_finger);
            progress.setProgressCompat(0, false);
            wave.setData(null);
        });
    }

    private void bindCamera() {
        resultShowing = false;
        resetState();
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                provider = future.get();
                provider.unbindAll();
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setTargetResolution(new Size(320, 240))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build();
                analysis.setAnalyzer(camExec, this::analyze);
                camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, analysis);
                boolean flash = camera.getCameraInfo().hasFlashUnit();
                btnTorch.setVisibility(flash ? View.VISIBLE : View.GONE);
                if (flash) {
                    camera.getCameraControl().enableTorch(torchOn);
                } else {
                    Toast.makeText(this, R.string.no_flash, Toast.LENGTH_LONG).show();
                }
                startPulseAnimation();
            } catch (Exception e) {
                Toast.makeText(this, R.string.err_camera, Toast.LENGTH_LONG).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void stopCamera() {
        try {
            if (camera != null) camera.getCameraControl().enableTorch(false);
            if (provider != null) provider.unbindAll();
        } catch (Exception ignored) {
        }
    }

    /** Locks exposure and white balance so the camera does not cancel out the pulse signal. */
    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private void lockExposure() {
        try {
            if (camera == null) return;
            CaptureRequestOptions opts = new CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
                    .build();
            Camera2CameraControl.from(camera.getCameraControl()).addCaptureRequestOptions(opts);
        } catch (Exception ignored) {
        }
    }

    // --------------------------------------------------------------- analysis (camera thread)

    private void analyze(ImageProxy image) {
        try {
            if (done) return;
            double[] rgb = meanRgb(image);
            long tMs = image.getImageInfo().getTimestamp() / 1_000_000L;
            process(rgb[0], rgb[1], tMs);
        } catch (Exception ignored) {
        } finally {
            image.close();
        }
    }

    /** Mean R, G, B of the centre half of the frame (YUV converted to RGB, sampled every 4th pixel). */
    private static double[] meanRgb(ImageProxy img) {
        ImageProxy.PlaneProxy[] p = img.getPlanes();
        ByteBuffer yb = p[0].getBuffer(), ub = p[1].getBuffer(), vb = p[2].getBuffer();
        int w = img.getWidth(), h = img.getHeight();
        int yRow = p[0].getRowStride(), yPix = p[0].getPixelStride();
        int uvRow = p[1].getRowStride(), uvPix = p[1].getPixelStride();
        int x0 = w / 4, x1 = w * 3 / 4, y0 = h / 4, y1 = h * 3 / 4;
        double sr = 0, sg = 0;
        int n = 0;
        for (int y = y0; y < y1; y += 4) {
            for (int x = x0; x < x1; x += 4) {
                int yy = yb.get(y * yRow + x * yPix) & 0xFF;
                int uvIdx = (y / 2) * uvRow + (x / 2) * uvPix;
                int u = (ub.get(uvIdx) & 0xFF) - 128;
                int v = (vb.get(uvIdx) & 0xFF) - 128;
                double r = yy + 1.402 * v;
                double g = yy - 0.344 * u - 0.714 * v;
                sr += Math.max(0, Math.min(255, r));
                sg += Math.max(0, Math.min(255, g));
                n++;
            }
        }
        return n == 0 ? new double[]{0, 0} : new double[]{sr / n, sg / n};
    }

    private void process(double r, double g, long tMs) {
        boolean finger = r >= th.fingerRedMin && g <= th.fingerGreenMax && r / (g + 1) >= th.fingerRatioMin;
        long warmupMs = th.warmupSeconds * 1000L;
        long totalMs = warmupMs + th.scanSeconds * 1000L;

        if (finger) {
            lastSeenMs = tMs;
            if (!active) {
                active = true;
                startMs = tMs;
                times.clear();
                reds.clear();
        greens.clear();
                waveCount = 0;
                liveBpm = 0;
                exposureLocked = false;
                ui.post(() -> tvStatus.setText(R.string.status_steady));
            }
            long el = tMs - startMs;
            if (el >= warmupMs) {
                times.add((tMs - startMs) / 1000.0);
                reds.add(r);
                greens.add(g);
                pushWave((float) -r);
            }
            if (!exposureLocked && el >= 3000) {
                exposureLocked = true;
                ui.post(this::lockExposure);
            }
            int pct = (int) Math.min(100, el * 100 / totalMs);
            ui.post(() -> progress.setProgressCompat(pct, true));

            // live BPM from a sliding 8 second window, once per second
            if (el >= warmupMs + 8000 && tMs - lastLiveMs >= 1000) {
                lastLiveMs = tMs;
                updateLive();
            }
            if (el >= 0 && el > totalMs - 4000 && el < totalMs) {
                ui.post(() -> tvStatus.setText(R.string.status_almost));
            }
            if (el >= totalMs) {
                done = true;
                finishScan();
            }
        } else if (active && tMs - lastSeenMs > 1000) {
            // finger lifted: restart the timer
            active = false;
            times.clear();
            reds.clear();
        greens.clear();
            waveCount = 0;
            liveBpm = 0;
            ui.post(() -> {
                tvStatus.setText(R.string.status_place_finger);
                tvBpm.setText(R.string.bpm_placeholder);
                progress.setProgressCompat(0, false);
                wave.setData(null);
            });
        }
    }

    private void pushWave(float v) {
        if (waveCount < WAVE_POINTS) {
            waveBuf[waveCount++] = v;
        } else {
            System.arraycopy(waveBuf, 1, waveBuf, 0, WAVE_POINTS - 1);
            waveBuf[WAVE_POINTS - 1] = v;
        }
        if (waveCount % 3 == 0) {
            final float[] copy = new float[waveCount];
            System.arraycopy(waveBuf, 0, copy, 0, waveCount);
            ui.post(() -> wave.setData(copy));
        }
    }

    private void updateLive() {
        int n = times.size();
        if (n < 60) return;
        double lastT = times.get(n - 1);
        int from = n - 1;
        while (from > 0 && times.get(from - 1) >= lastT - 8.0) from--;
        double[] t = new double[n - from], v = new double[n - from];
        for (int i = from; i < n; i++) {
            t[i - from] = times.get(i);
            v[i - from] = reds.get(i);
        }
        HeartRateProcessor.Result res = HeartRateProcessor.analyze(t, v);
        if (res.validIbis >= 3 && res.bpm >= 40 && res.bpm <= 220) {
            liveBpm = (int) Math.round(res.bpm);
            ui.post(() -> tvBpm.setText(String.valueOf(liveBpm)));
        }
    }

    private void finishScan() {
        double[] t = new double[times.size()], v = new double[times.size()];
        for (int i = 0; i < t.length; i++) {
            t[i] = times.get(i);
            v[i] = reds.get(i);
        }
        HeartRateProcessor.Result res = HeartRateProcessor.analyze(t, v);
        // The green channel is sometimes cleaner (red can saturate under the flash): keep the better one.
        if (greens.size() == t.length) {
            double[] gv = new double[t.length];
            for (int i = 0; i < gv.length; i++) gv[i] = greens.get(i);
            HeartRateProcessor.Result alt = HeartRateProcessor.analyze(t, gv);
            if (alt.ok && (!res.ok || alt.quality > res.quality + 5)) res = alt;
        }
        final HeartRateProcessor.Result best = res;
        ui.post(() -> {
            stopCamera();
            showResult(best);
        });
    }

    private void startPulseAnimation() {
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                int bpm = liveBpm;
                if (bpm > 0 && !isFinishing()) {
                    ring.animate().scaleX(1.07f).scaleY(1.07f).setDuration(120)
                            .withEndAction(() -> ring.animate().scaleX(1f).scaleY(1f).setDuration(160).start())
                            .start();
                }
                ui.postDelayed(this, bpm > 0 ? 60000L / bpm : 800L);
            }
        }, 800);
    }

    // -------------------------------------------------------------------------- result

    private void showResult(HeartRateProcessor.Result res) {
        resultShowing = true;
        boolean lowQuality = !res.ok || res.quality < th.minQuality;
        if (!res.ok) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.low_quality_title)
                    .setMessage(R.string.low_quality_msg)
                    .setCancelable(false)
                    .setPositiveButton(R.string.retake, (d, w) -> bindCamera())
                    .setNegativeButton(R.string.close, (d, w) -> finish())
                    .show();
            return;
        }
        View view = getLayoutInflater().inflate(R.layout.dialog_heart_result, null);
        int bpm = (int) Math.round(res.bpm);
        TextView tvBig = view.findViewById(R.id.rBpm);
        TextView tvLabel = view.findViewById(R.id.rLabel);
        TextView tvQuality = view.findViewById(R.id.rQuality);
        TextView tvMsg = view.findViewById(R.id.rMessage);
        TextView tvEmergency = view.findViewById(R.id.rEmergency);
        TextView tvExp = view.findViewById(R.id.rExperimental);
        TextView tvCompare = view.findViewById(R.id.rCompare);
        TextView tvCaption = view.findViewById(R.id.rBigCaption);
        ZoneBarView zone = view.findViewById(R.id.rZone);
        Switch swResting = view.findViewById(R.id.swResting);
        CheckBox cbChest = view.findViewById(R.id.cbChest);
        EditText etNote = view.findViewById(R.id.etNote);

        tvBig.setText(String.valueOf(bpm));
        tvCaption.setText(R.string.heart_caption);
        tvQuality.setText("");
        tvExp.setVisibility(View.GONE);
        swResting.setChecked(true);
        zone.setZones(new float[]{40, th.hrAmberMin, th.hrGreenMin, th.hrGreenMax, th.hrAmberMax, 160},
                ResultUi.colors(this, R.color.status_red, R.color.status_amber, R.color.status_green,
                        R.color.status_amber, R.color.status_red));
        zone.setValue(bpm);
        zone.setVisibility(View.VISIBLE);
        String[][] details = {
                {getString(R.string.detail_quality), getString(R.string.val_pct, (int) Math.round(res.quality))},
                {getString(R.string.detail_beats), String.valueOf(res.validIbis)},
                {getString(R.string.detail_hrv), getString(R.string.val_ms, (int) Math.round(res.hrvMs))},
                {getString(R.string.detail_range), getString(R.string.detail_range_val)}};
        ResultUi.details(view.findViewById(R.id.rDetails), details);

        // compare with the average of the user's recent resting scans
        final String uid = Session.uid();
        AppDatabase.IO.execute(() -> {
            int sum = 0, n = 0;
            try {
                for (ScanEntity old : AppDatabase.get(getApplicationContext()).scanDao().recentOfType(uid, "heart")) {
                    JSONObject m = new JSONObject(old.metricsJson);
                    if (m.optBoolean("resting", true) && !SnapshotEngine.NONE.equals(old.level)) {
                        int b = m.optInt("bpm", 0);
                        if (b > 0 && n < 5) { sum += b; n++; }
                    }
                }
            } catch (Exception ignored) { }
            final int avg = n == 0 ? 0 : Math.round(sum / (float) n);
            ui.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (avg == 0) tvCompare.setText(R.string.cmp_first);
                else if (Math.abs(bpm - avg) <= 2) tvCompare.setText(getString(R.string.cmp_same, avg));
                else if (bpm > avg) tvCompare.setText(getString(R.string.cmp_up, bpm - avg, avg));
                else tvCompare.setText(getString(R.string.cmp_down, avg - bpm, avg));
            });
        });

        Runnable refresh = () -> {
            boolean resting = swResting.isChecked();
            String level = SnapshotEngine.NONE;
            String meaning;
            String[] tips;
            if (lowQuality) {
                meaning = getString(R.string.low_quality_msg);
                tips = new String[0];
            } else if (!resting) {
                meaning = getString(R.string.heart_meaning_notrest);
                tips = getResources().getStringArray(R.array.tips_heart_notrest);
            } else {
                level = SnapshotEngine.levelForBpm(bpm, th);
                int meaningRes, tipsRes;
                if (bpm < th.hrAmberMin) { meaningRes = R.string.heart_meaning_vlow; tipsRes = R.array.tips_heart_vlow; }
                else if (bpm < th.hrGreenMin) { meaningRes = R.string.heart_meaning_low; tipsRes = R.array.tips_heart_low; }
                else if (bpm <= th.hrGreenMax) { meaningRes = R.string.heart_meaning_ok; tipsRes = R.array.tips_heart_ok; }
                else if (bpm <= th.hrAmberMax) { meaningRes = R.string.heart_meaning_high; tipsRes = R.array.tips_heart_high; }
                else { meaningRes = R.string.heart_meaning_vhigh; tipsRes = R.array.tips_heart_vhigh; }
                meaning = getString(meaningRes, bpm);
                tips = getResources().getStringArray(tipsRes);
            }
            String label = lowQuality ? getString(R.string.low_quality_title)
                    : getString(SnapshotEngine.heartLabelRes(bpm, resting)) + " \u00b7 "
                    + getString(SnapshotEngine.statusWordRes(level));
            ResultUi.banner(view.findViewById(R.id.rBanner), (ImageView) view.findViewById(R.id.rBannerIcon),
                    tvLabel, level, label);
            tvMsg.setText(meaning);
            ResultUi.tips(view.findViewById(R.id.rTips), view.findViewById(R.id.rTipsTitle), tips);
            tvEmergency.setVisibility(cbChest.isChecked() ? View.VISIBLE : View.GONE);
        };
        swResting.setOnCheckedChangeListener((b, c) -> refresh.run());
        cbChest.setOnCheckedChangeListener((b, c) -> refresh.run());
        refresh.run();

        view.findViewById(R.id.btnShare).setOnClickListener(x -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_scan_text, bpm)
                    + "\n" + getString(R.string.disclaimer));
            startActivity(Intent.createChooser(i, getString(R.string.share)));
        });

        new MaterialAlertDialogBuilder(this)
                .setView(view)
                .setCancelable(false)
                .setPositiveButton(R.string.save, (d, w) -> {
                    boolean resting = swResting.isChecked();
                    ScanEntity s = new ScanEntity();
                    s.id = UUID.randomUUID().toString();
                    s.ownerUid = Session.uid();
                    s.type = "heart";
                    s.createdAt = System.currentTimeMillis();
                    s.quality = (int) Math.round(res.quality);
                    // low quality or "not resting" scans are kept but never counted in the Snapshot
                    s.level = (lowQuality || !resting) ? SnapshotEngine.NONE : SnapshotEngine.levelForBpm(bpm, th);
                    s.note = etNote.getText().toString().trim();
                    try {
                        JSONObject m = new JSONObject();
                        m.put("bpm", bpm);
                        m.put("hrvMs", Math.round(res.hrvMs));
                        m.put("resting", resting);
                        m.put("chestPain", cbChest.isChecked());
                        s.metricsJson = m.toString();
                        JSONArray a = new JSONArray();
                        for (float f : res.wave) a.put(Math.round(f * 1000) / 1000.0);
                        s.waveformJson = a.toString();
                    } catch (Exception ignored) {
                        s.metricsJson = "{\"bpm\":" + bpm + "}";
                        s.waveformJson = "[]";
                    }
                    ScanRepo.save(this, s);
                    Toast.makeText(this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton(R.string.retake, (d, w) -> bindCamera())
                .setNeutralButton(R.string.close, (d, w) -> finish())
                .show();
    }
}
