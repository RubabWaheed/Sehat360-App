package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.ResultUi;
import com.sehatscan360.app.ui.common.ZoneBarView;

/** Adult BMI calculator (WHO bands) with a coloured result, healthy weight range and tips. Nothing is stored. */
public class BmiActivity extends AppCompatActivity {

    /** BMI = kg / m^2. Returns -1 if the inputs are outside a sensible range. */
    static double bmi(double heightCm, double weightKg) {
        if (heightCm < 100 || heightCm > 250 || weightKg < 20 || weightKg > 300) return -1;
        double m = heightCm / 100.0;
        return weightKg / (m * m);
    }

    /** green = healthy, amber = under or overweight, red = obese range. */
    static String levelFor(double bmi) {
        if (bmi < 18.5) return "amber";
        if (bmi < 25) return "green";
        if (bmi < 30) return "amber";
        return "red";
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bmi);
        findViewById(R.id.btnBackBmi).setOnClickListener(v -> finish());
        EditText etH = findViewById(R.id.etHeight);
        EditText etW = findViewById(R.id.etWeight);
        View card = findViewById(R.id.cardBmi);
        findViewById(R.id.btnBmi).setOnClickListener(v -> {
            double h, w;
            try {
                h = Double.parseDouble(etH.getText().toString().trim());
                w = Double.parseDouble(etW.getText().toString().trim());
            } catch (NumberFormatException e) {
                Toast.makeText(this, R.string.bmi_invalid, Toast.LENGTH_LONG).show();
                return;
            }
            double b = bmi(h, w);
            if (b < 0) {
                Toast.makeText(this, R.string.bmi_invalid, Toast.LENGTH_LONG).show();
                return;
            }
            show(b, h, w);
            card.setVisibility(View.VISIBLE);
        });
    }

    private void show(double b, double heightCm, double weightKg) {
        String level = levelFor(b);
        int titleRes, textRes, tipsRes;
        if (b < 18.5) { titleRes = R.string.bmi_under_title; textRes = R.string.bmi_under; tipsRes = R.array.tips_bmi_under; }
        else if (b < 25) { titleRes = R.string.bmi_normal_title; textRes = R.string.bmi_normal; tipsRes = R.array.tips_bmi_normal; }
        else if (b < 30) { titleRes = R.string.bmi_over_title; textRes = R.string.bmi_over; tipsRes = R.array.tips_bmi_over; }
        else { titleRes = R.string.bmi_obese_title; textRes = R.string.bmi_obese; tipsRes = R.array.tips_bmi_obese; }

        ResultUi.banner(findViewById(R.id.bmiBanner), (ImageView) findViewById(R.id.bmiBannerIcon),
                (TextView) findViewById(R.id.tvBmiStatus), level, getString(titleRes));
        ((TextView) findViewById(R.id.tvBmiValue)).setText(getString(R.string.bmi_result, b));

        ZoneBarView zone = findViewById(R.id.bmiZone);
        zone.setZones(new float[]{12, 18.5f, 25, 30, 42},
                ResultUi.colors(this, R.color.status_amber, R.color.status_green, R.color.status_amber, R.color.status_red));
        zone.setValue((float) b);

        ((TextView) findViewById(R.id.tvBmiText)).setText(textRes);

        double m = heightCm / 100.0;
        double lo = 18.5 * m * m, hi = 24.9 * m * m;
        ((TextView) findViewById(R.id.tvBmiRange)).setText(
                getString(R.string.bmi_healthy_range, (int) Math.ceil(lo), (int) Math.floor(hi)));
        TextView diff = findViewById(R.id.tvBmiDiff);
        if (weightKg > hi) diff.setText(getString(R.string.bmi_diff_up, weightKg - hi));
        else if (weightKg < lo) diff.setText(getString(R.string.bmi_diff_down, lo - weightKg));
        else diff.setText(R.string.bmi_diff_ok);

        ResultUi.tips((LinearLayout) findViewById(R.id.bmiTips), findViewById(R.id.bmiTipsTitle),
                getResources().getStringArray(tipsRes));
    }
}
