package com.sehatscan360.app.ui.scan;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Size;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.common.util.concurrent.ListenableFuture;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ml.EyelidAnalyzer;
import com.sehatscan360.app.ml.EyelidClassifier;
import com.sehatscan360.app.ml.SnapshotEngine;

import org.json.JSONObject;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Eyelid scan: camera preview with a guide box. After "Start" the average colour inside the box
 * is collected for 3 seconds and analysed by EyelidAnalyzer.
 */
public class EyelidScanActivity extends AppCompatActivity {
    private static final long COLLECT_MS = 3000;

    private PreviewView preview;
    private TextView tvStatus;
    private Button btnStart;
    private LinearProgressIndicator progress;
    private ProcessCameraProvider provider;
    private Camera camera;
    private final ExecutorService camExec = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private volatile EyelidClassifier classifier;     // null = model file missing, colour rules only
    private long lastModelMs;
    private final List<Float> modelProbs = new ArrayList<>();  // camera thread only
    private boolean modelTried;       // guarded by ensureModel()
    private volatile boolean modelFailed;
    private long lastHintMs;           // camera thread only

    private synchronized void ensureModel() {
        if (modelTried) return;
        modelTried = true;
        classifier = EyelidClassifier.tryLoad(getApplicationContext());
    }

    private volatile boolean collecting;
    private long startMs;
    private final List<double[]> frames = new ArrayList<>(); // camera thread only

    private final ActivityResultLauncher<String> permission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) bindCamera(); else showPermissionDenied();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_eyelid_scan);
        preview = findViewById(R.id.preview);
        tvStatus = findViewById(R.id.tvStatus);
        btnStart = findViewById(R.id.btnStart);
        progress = findViewById(R.id.progress);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        new Thread(this::ensureModel).start(); // load the model while the person aims the camera
        btnStart.setOnClickListener(v -> {
            synchronized (frames) { frames.clear(); modelProbs.clear(); }
            startMs = 0;
            lastModelMs = 0;
            collecting = true;
            btnStart.setEnabled(false);
            tvStatus.setText(R.string.eyelid_hold);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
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
        collecting = false;
        try { if (provider != null) provider.unbindAll(); } catch (Exception ignored) { }
    }

    @Override
    protected void onDestroy() {
        camExec.shutdown();
        EyelidClassifier c = classifier;
        if (c != null) c.close();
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

    private void bindCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                provider = future.get();
                provider.unbindAll();
                Preview p = new Preview.Builder().build();
                p.setSurfaceProvider(preview.getSurfaceProvider());
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setTargetResolution(new Size(640, 480))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build();
                analysis.setAnalyzer(camExec, this::analyze);
                // the front camera is easier to aim at your own eye; fall back to the back camera
                CameraSelector sel = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                        ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
                camera = provider.bindToLifecycle(this, sel, p, analysis);
                btnStart.setEnabled(true);
                tvStatus.setText(R.string.eyelid_help);
            } catch (Exception e) {
                Toast.makeText(this, R.string.err_camera, Toast.LENGTH_LONG).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    // --------------------------------------------------------- camera thread

    private void analyze(ImageProxy image) {
        try {
            long tMs = image.getImageInfo().getTimestamp() / 1_000_000L;
            if (!collecting) {
                if (tMs - lastHintMs >= 500) { // live light check before Start
                    lastHintMs = tMs;
                    double[] c = centreRgb(image);
                    final double bright = (c[0] + c[1] + c[2]) / 3.0;
                    ui.post(() -> {
                        if (btnStart.isEnabled()) tvStatus.setText(bright < 60 ? R.string.eyelid_hint_dark
                                : bright > 235 ? R.string.eyelid_hint_bright : R.string.eyelid_hint_ok);
                    });
                }
                return;
            }
            ensureModel();
            if (startMs == 0) startMs = tMs;
            long el = tMs - startMs;
            final int pct = (int) Math.min(100, el * 100 / COLLECT_MS);
            ui.post(() -> progress.setProgress(pct));
            if (el >= COLLECT_MS) {
                collecting = false;
                finishCollect();
                return;
            }
            // the first 0.6 s is skipped: auto exposure and white balance are still settling
            if (el >= 600) {
                double[] rgb = centreRgb(image);
                synchronized (frames) { frames.add(rgb); }
            }
            // model: one reading about every 500 ms. A failing model must never stop the scan.
            EyelidClassifier cl = classifier;
            if (cl != null && !modelFailed && el >= 800 && tMs - lastModelMs >= 500) {
                lastModelMs = tMs;
                try {
                    float p = cl.classify(squareCrop224(image));
                    synchronized (frames) { modelProbs.add(p); }
                } catch (Throwable t) {
                    modelFailed = true; // fall back to the colour rules
                }
            }
        } catch (Exception ignored) {
        } finally {
            image.close();
        }
    }

    /** Mean R, G, B of the centre 40% of the frame (inside the guide box). */
    private static double[] centreRgb(ImageProxy img) {
        ImageProxy.PlaneProxy[] p = img.getPlanes();
        ByteBuffer yb = p[0].getBuffer(), ub = p[1].getBuffer(), vb = p[2].getBuffer();
        int w = img.getWidth(), h = img.getHeight();
        int yRow = p[0].getRowStride(), yPix = p[0].getPixelStride();
        int uvRow = p[1].getRowStride(), uvPix = p[1].getPixelStride();
        int x0 = w * 3 / 10, x1 = w * 7 / 10, y0 = h * 3 / 10, y1 = h * 7 / 10;
        double sr = 0, sg = 0, sb = 0;
        int n = 0;
        for (int y = y0; y < y1; y += 2) {
            for (int x = x0; x < x1; x += 2) {
                int yy = yb.get(y * yRow + x * yPix) & 0xFF;
                int uvIdx = (y / 2) * uvRow + (x / 2) * uvPix;
                int u = (ub.get(uvIdx) & 0xFF) - 128;
                int v = (vb.get(uvIdx) & 0xFF) - 128;
                sr += clamp(yy + 1.402 * v);
                sg += clamp(yy - 0.344 * u - 0.714 * v);
                sb += clamp(yy + 1.772 * u);
                n++;
            }
        }
        return n == 0 ? new double[]{0, 0, 0} : new double[]{sr / n, sg / n, sb / n};
    }

    /**
     * Centre square of the UPRIGHT picture (side = half of the short side), turned upright with the
     * frame's rotation, resampled to 224 x 224, RGB, raw 0..255.
     */
    private static float[] squareCrop224(ImageProxy img) {
        ImageProxy.PlaneProxy[] p = img.getPlanes();
        ByteBuffer yb = p[0].getBuffer(), ub = p[1].getBuffer(), vb = p[2].getBuffer();
        int w = img.getWidth(), h = img.getHeight();
        int rot = img.getImageInfo().getRotationDegrees();
        int yRow = p[0].getRowStride(), yPix = p[0].getPixelStride();
        int uvRow = p[1].getRowStride(), uvPix = p[1].getPixelStride();
        int uw = (rot == 90 || rot == 270) ? h : w, uh = (rot == 90 || rot == 270) ? w : h;
        double side = 0.5 * Math.min(uw, uh);
        double ux0 = (uw - side) / 2.0, uy0 = (uh - side) / 2.0;
        int n = EyelidClassifier.SIZE;
        float[] out = new float[n * n * 3];
        int k = 0;
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                int u = (int) Math.min(uw - 1, ux0 + (i + 0.5) / n * side);
                int v = (int) Math.min(uh - 1, uy0 + (j + 0.5) / n * side);
                int x, y;
                switch (rot) {
                    case 90:  x = v;          y = h - 1 - u; break;
                    case 180: x = w - 1 - u;  y = h - 1 - v; break;
                    case 270: x = w - 1 - v;  y = u;         break;
                    default:  x = u;          y = v;
                }
                int yy = yb.get(y * yRow + x * yPix) & 0xFF;
                int uvIdx = (y / 2) * uvRow + (x / 2) * uvPix;
                int cu = (ub.get(uvIdx) & 0xFF) - 128;
                int cv = (vb.get(uvIdx) & 0xFF) - 128;
                out[k++] = (float) clamp(yy + 1.402 * cv);
                out[k++] = (float) clamp(yy - 0.344 * cu - 0.714 * cv);
                out[k++] = (float) clamp(yy + 1.772 * cu);
            }
        }
        return out;
    }

    private static double clamp(double v) { return Math.max(0, Math.min(255, v)); }

    private void finishCollect() {
        double[] r, g, b;
        synchronized (frames) {
            int n = frames.size();
            r = new double[n]; g = new double[n]; b = new double[n];
            for (int i = 0; i < n; i++) {
                r[i] = frames.get(i)[0];
                g[i] = frames.get(i)[1];
                b[i] = frames.get(i)[2];
            }
        }
        final EyelidAnalyzer.Result res = EyelidAnalyzer.analyze(r, g, b);
        float mean = -1;
        synchronized (frames) {
            if (!modelProbs.isEmpty()) {
                double sum = 0;
                for (float f : modelProbs) sum += f;
                mean = (float) (sum / modelProbs.size());
            }
        }
        final float pAnemic = modelFailed ? -1f : mean;
        ui.post(() -> showResult(res, pAnemic));
    }

    private void resetUi() {
        btnStart.setEnabled(true);
        progress.setProgress(0);
        tvStatus.setText(R.string.eyelid_help);
    }

    // ----------------------------------------------------------------- result

    private void showResult(EyelidAnalyzer.Result r, float pAnemic) {
        if (!r.ok || r.quality < 40) {
            ScanResultDialog.retry(this, R.string.eyelid_retry_title, R.string.eyelid_retry_msg, this::resetUi);
            return;
        }
        final boolean useModel = pAnemic >= 0;
        final String risk = useModel ? EyelidClassifier.risk(pAnemic) : "";
        if ("unclear".equals(risk)) {
            ScanResultDialog.retry(this, R.string.eyelid_unclear_title, R.string.eyelid_unclear_msg, this::resetUi);
            return;
        }
        // the trained model is a screening hint: it never makes the level worse than amber
        final String base = useModel ? ("low".equals(risk) ? "green" : "amber") : r.level;
        final String level = r.quality < 60 ? SnapshotEngine.NONE : base;
        String big;
        String message;
        if (useModel) {
            big = getString("low".equals(risk) ? R.string.risk_low : "medium".equals(risk) ? R.string.risk_medium : R.string.risk_high);
            message = getString("low".equals(risk) ? R.string.eyelid_model_low
                    : "medium".equals(risk) ? R.string.eyelid_model_medium : R.string.eyelid_model_high)
                    + "\n\n" + getString(R.string.eyelid_model_note);
        } else {
            big = Math.round(r.redShare * 100) + "%";
            message = getString("green".equals(r.level) ? R.string.eyelid_msg_green : R.string.eyelid_msg_amber)
                    + "\n\n" + getString(R.string.eyelid_note);
        }
        ScanResultDialog.Extras ex = new ScanResultDialog.Extras();
        if (useModel) {
            ex.edges = new float[]{0, 35, 65, 100};
            ex.colorRes = new int[]{R.color.status_green, R.color.status_amber, R.color.status_red};
            ex.value = Math.round(pAnemic * 100);
            ex.labelSuffix = "%";
            ex.bigCaption = getString(R.string.eyelid_caption_model, Math.round(pAnemic * 100));
            ex.tips = getResources().getStringArray("low".equals(risk) ? R.array.tips_eye_low
                    : "medium".equals(risk) ? R.array.tips_eye_medium : R.array.tips_eye_high);
            ex.details = new String[][]{
                    {getString(R.string.detail_risk), getString(R.string.val_pct, (int) Math.round(pAnemic * 100))},
                    {getString(R.string.detail_light), String.valueOf(Math.round(r.brightness))}};
        } else {
            ex.edges = new float[]{0, 42, 100};
            ex.colorRes = new int[]{R.color.status_amber, R.color.status_green};
            ex.value = Math.round(r.redShare * 100);
            ex.labelSuffix = "%";
            ex.bigCaption = getString(R.string.eyelid_caption_rule);
            ex.tips = getResources().getStringArray(R.array.tips_eye_rule);
            ex.details = new String[][]{
                    {getString(R.string.detail_redshare), getString(R.string.val_pct, (int) Math.round(r.redShare * 100))},
                    {getString(R.string.detail_light), String.valueOf(Math.round(r.brightness))}};
        }
        ScanResultDialog.show(this, big, getString(R.string.eyelid_label)
                        + " · " + getString(SnapshotEngine.statusWordRes(level)), level, message, (int) Math.round(r.quality),
                getString(R.string.share_eyelid), ex, new ScanResultDialog.Callback() {
                    @Override public void onSave(String note) {
                        try {
                            JSONObject m = new JSONObject();
                            m.put("redShare", Math.round(r.redShare * 1000) / 1000.0);
                            m.put("brightness", Math.round(r.brightness));
                            if (useModel) {
                                m.put("pAnemic", Math.round(pAnemic * 1000) / 1000.0);
                                m.put("risk", risk);
                                m.put("model", "nazar_eye_v3");
                            }
                            ScanRepo.saveNew(EyelidScanActivity.this, "eyelid", m, level, (int) Math.round(r.quality), note);
                            Toast.makeText(EyelidScanActivity.this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
                        } catch (Exception ignored) { }
                        finish();
                    }
                    @Override public void onRetake() { resetUi(); }
                });
    }
}
