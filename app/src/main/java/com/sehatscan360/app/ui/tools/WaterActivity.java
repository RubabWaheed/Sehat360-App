package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.ResultUi;
import com.sehatscan360.app.util.Prefs;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Daily water tracker: add glasses, set a goal, see the last 7 days. Stored on this phone. */
public class WaterActivity extends AppCompatActivity {
    private TextView tvCount, tvMsg, tvGoal;
    private LinearProgressIndicator progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_water);
        tvCount = findViewById(R.id.tvWaterCount);
        tvMsg = findViewById(R.id.tvWaterMsg);
        tvGoal = findViewById(R.id.tvWaterGoal);
        progress = findViewById(R.id.waterProgress);
        findViewById(R.id.btnBackWater).setOnClickListener(v -> finish());
        ((Button) findViewById(R.id.btnWaterAdd)).setOnClickListener(v -> {
            Prefs.setWaterToday(this, Prefs.waterToday(this) + 1);
            refresh();
        });
        findViewById(R.id.btnWaterUndo).setOnClickListener(v -> {
            Prefs.setWaterToday(this, Prefs.waterToday(this) - 1);
            refresh();
        });
        findViewById(R.id.btnGoalMinus).setOnClickListener(v -> {
            Prefs.setWaterGoal(this, Prefs.waterGoal(this) - 1);
            refresh();
        });
        findViewById(R.id.btnGoalPlus).setOnClickListener(v -> {
            Prefs.setWaterGoal(this, Prefs.waterGoal(this) + 1);
            refresh();
        });
        refresh();
    }

    private void refresh() {
        int goal = Prefs.waterGoal(this);
        int today = Prefs.waterToday(this);
        tvCount.setText(getString(R.string.water_count, today, goal));
        tvGoal.setText(getString(R.string.water_goal_label, goal));
        progress.setProgress(Math.min(100, today * 100 / goal));
        tvMsg.setText(today >= goal ? getString(R.string.water_done) : getString(R.string.water_left, goal - today));

        SimpleDateFormat key = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat label = new SimpleDateFormat("EEE d MMM", Locale.getDefault());
        String[][] rows = new String[7][];
        Calendar cal = Calendar.getInstance();
        for (int i = 0; i < 7; i++) {
            int n = Prefs.water(this, key.format(cal.getTime()));
            rows[i] = new String[]{label.format(cal.getTime()), n + " / " + goal};
            cal.add(Calendar.DAY_OF_YEAR, -1);
        }
        ResultUi.details((LinearLayout) findViewById(R.id.waterWeek), rows);
    }
}
