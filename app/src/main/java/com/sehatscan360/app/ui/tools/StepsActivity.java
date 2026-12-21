package com.sehatscan360.app.ui.tools;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.LifeCalc;
import com.sehatscan360.app.ui.common.CardUi;
import com.sehatscan360.app.util.Prefs;

import java.time.LocalDate;
import java.util.Locale;

/** Step counter using the phone's own step sensor. Counting starts from the moment you first open this screen today. */
public class StepsActivity extends AppCompatActivity implements SensorEventListener {
    private SensorManager sm;
    private Sensor counter;
    private TextView big, info;
    private LinearLayout out;
    private final ActivityResultLauncher<String> perm = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), ok -> start());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvCTitle)).setText(R.string.st_title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(R.string.st_intro);
        LinearLayout root = findViewById(R.id.cContent);
        big = CardUi.text(this, root, "0", 56, true, com.google.android.material.R.attr.colorPrimary, false);
        big.setGravity(android.view.Gravity.CENTER);
        big.setPadding(0, CardUi.dp(this, 24), 0, 0);
        info = CardUi.text(this, root, "", 14, false, com.google.android.material.R.attr.colorOnSurfaceVariant, false);
        info.setGravity(android.view.Gravity.CENTER);
        out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        root.addView(out);
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        counter = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        if (counter == null) {
            info.setText(R.string.st_none);
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 29 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            info.setText(R.string.st_perm);
            perm.launch(Manifest.permission.ACTIVITY_RECOGNITION);
        } else {
            start();
        }
    }

    private void start() {
        if (counter == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 29 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            info.setText(R.string.st_denied);
            return;
        }
        info.setText(R.string.st_wait);
        sm.registerListener(this, counter, SensorManager.SENSOR_DELAY_UI);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sm != null) sm.unregisterListener(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (counter != null && ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION)
                == PackageManager.PERMISSION_GRANTED) start();
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        long v = (long) e.values[0];
        long today = LocalDate.now().toEpochDay();
        boolean same = Prefs.lng(this, "steps_day") == today;
        long[] r = LifeCalc.steps(same, Prefs.lng(this, "steps_base"), v);
        Prefs.put(this, "steps_day", today);
        Prefs.put(this, "steps_base", r[0]);
        long goal = 8000;
        big.setText(String.format(Locale.US, "%,d", r[1]));
        info.setText(getString(R.string.st_info, (int) goal, (int) Math.min(100, r[1] * 100 / goal)));
        out.removeAllViews();
        double km = r[1] * 0.0007, kcal = r[1] * 0.04;
        CardUi.card(this, out, getString(R.string.st_est), String.format(Locale.US, getString(R.string.st_est_b), km, kcal), 0);
        CardUi.card(this, out, getString(R.string.st_why), getString(R.string.st_why_b), 0);
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }
}
