package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.ChipGroup;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.Nutrition;
import com.sehatscan360.app.ui.common.CardUi;

/** Daily calories, protein, carbs, fat and water estimate. */
public class CalorieActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calorie);
        findViewById(R.id.btnBackK).setOnClickListener(v -> finish());
        EditText etAge = findViewById(R.id.etAge), etH = findViewById(R.id.etHeight), etW = findViewById(R.id.etWeight);
        ChipGroup sex = findViewById(R.id.chipSex), act = findViewById(R.id.chipAct), goal = findViewById(R.id.chipGoal);
        LinearLayout out = findViewById(R.id.calOut);
        findViewById(R.id.btnCalc).setOnClickListener(v -> {
            try {
                int age = Integer.parseInt(etAge.getText().toString().trim());
                double cm = Double.parseDouble(etH.getText().toString().trim().replace(',', '.'));
                double kg = Double.parseDouble(etW.getText().toString().trim().replace(',', '.'));
                if (!Nutrition.valid(age, cm, kg)) throw new NumberFormatException();
                int a = act.getCheckedChipId() == R.id.act1 ? 1 : act.getCheckedChipId() == R.id.act2 ? 2 : act.getCheckedChipId() == R.id.act3 ? 3 : 0;
                int g = goal.getCheckedChipId() == R.id.goalLose ? -1 : goal.getCheckedChipId() == R.id.goalGain ? 1 : 0;
                Nutrition.Result r = Nutrition.compute(sex.getCheckedChipId() != R.id.sexFemale, age, cm, kg, a, g);
                out.removeAllViews();
                CardUi.card(this, out, getString(R.string.cal_result_kcal, r.kcal), getString(R.string.cal_result_bmr, r.bmr), R.color.status_green);
                CardUi.card(this, out, getString(R.string.cal_macros), getString(R.string.cal_macros_body, r.proteinG, r.carbsG, r.fatG), 0);
                CardUi.card(this, out, getString(R.string.cal_water), getString(R.string.cal_water_body, r.waterL), 0);
                CardUi.card(this, out, null, getString(R.string.cal_note), 0);
            } catch (NumberFormatException e) {
                Toast.makeText(this, R.string.cal_err, Toast.LENGTH_LONG).show();
            }
        });
    }
}
