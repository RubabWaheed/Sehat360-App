package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.Actions;
import com.sehatscan360.app.ui.common.ResultUi;

/** Rule-based symptom check. It only suggests how urgent things may be; it never diagnoses. */
public class SymptomActivity extends AppCompatActivity {
    // indexes into R.array.symptoms_common
    static final int FEVER = 0, COUGH = 1, THROAT = 2, HEADACHE = 3, ACHE = 4, NAUSEA = 5, LOOSE = 6,
            TIRED = 7, DIZZY = 8, RASH = 9;

    enum Advice { EMERGENCY, FLU, GUT, HEAD, MANY, MILD }

    /** Pure decision rules. red = serious signs, common = ordinary symptoms. */
    static Advice decide(boolean[] red, boolean[] common) {
        for (boolean r : red) if (r) return Advice.EMERGENCY;
        int n = 0;
        for (boolean c : common) if (c) n++;
        boolean flu = common[FEVER] && (common[COUGH] || common[THROAT] || common[ACHE]);
        boolean gut = common[NAUSEA] || common[LOOSE];
        boolean head = common[HEADACHE] || common[DIZZY];
        if (n >= 5) return Advice.MANY;
        if (flu) return Advice.FLU;
        if (gut) return Advice.GUT;
        if (head && n <= 2) return Advice.HEAD;
        if (n >= 3) return Advice.MANY;
        return Advice.MILD;
    }

    private final CheckBox[] redBoxes = new CheckBox[5];
    private final CheckBox[] commonBoxes = new CheckBox[10];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_symptoms);
        findViewById(R.id.btnBackSym).setOnClickListener(v -> finish());
        fill((LinearLayout) findViewById(R.id.symRed), getResources().getStringArray(R.array.symptoms_red), redBoxes);
        fill((LinearLayout) findViewById(R.id.symCommon), getResources().getStringArray(R.array.symptoms_common), commonBoxes);
        findViewById(R.id.btnSymCheck).setOnClickListener(v -> check());
        findViewById(R.id.btnSymHospital).setOnClickListener(v -> Actions.hospitals(this));
    }

    private void fill(LinearLayout box, String[] labels, CheckBox[] out) {
        for (int i = 0; i < out.length && i < labels.length; i++) {
            CheckBox cb = new CheckBox(this);
            cb.setText(labels[i]);
            cb.setMinHeight(ResultUi.dp(this, 48));
            box.addView(cb);
            out[i] = cb;
        }
    }

    private void check() {
        boolean[] red = new boolean[redBoxes.length];
        boolean[] common = new boolean[commonBoxes.length];
        boolean any = false;
        for (int i = 0; i < red.length; i++) { red[i] = redBoxes[i].isChecked(); any |= red[i]; }
        for (int i = 0; i < common.length; i++) { common[i] = commonBoxes[i].isChecked(); any |= common[i]; }
        if (!any) {
            Toast.makeText(this, R.string.symptom_none, Toast.LENGTH_SHORT).show();
            return;
        }
        Advice a = decide(red, common);
        String level;
        int titleRes, msgRes, tipsRes;
        switch (a) {
            case EMERGENCY: level = "red"; titleRes = R.string.symptom_r_emergency_t; msgRes = R.string.symptom_r_emergency_m; tipsRes = R.array.tips_sym_emergency; break;
            case FLU: level = "amber"; titleRes = R.string.symptom_r_flu_t; msgRes = R.string.symptom_r_flu_m; tipsRes = R.array.tips_sym_flu; break;
            case GUT: level = "amber"; titleRes = R.string.symptom_r_gut_t; msgRes = R.string.symptom_r_gut_m; tipsRes = R.array.tips_sym_gut; break;
            case HEAD: level = "amber"; titleRes = R.string.symptom_r_head_t; msgRes = R.string.symptom_r_head_m; tipsRes = R.array.tips_sym_head; break;
            case MANY: level = "amber"; titleRes = R.string.symptom_r_many_t; msgRes = R.string.symptom_r_many_m; tipsRes = R.array.tips_sym_many; break;
            default: level = "green"; titleRes = R.string.symptom_r_mild_t; msgRes = R.string.symptom_r_mild_m; tipsRes = R.array.tips_sym_mild; break;
        }
        ResultUi.banner(findViewById(R.id.symBanner), (ImageView) findViewById(R.id.symBannerIcon),
                (TextView) findViewById(R.id.tvSymTitle), level, getString(titleRes));
        ((TextView) findViewById(R.id.tvSymMsg)).setText(msgRes);
        ResultUi.tips((LinearLayout) findViewById(R.id.symTips), findViewById(R.id.symTipsTitle),
                getResources().getStringArray(tipsRes));
        Button call = findViewById(R.id.btnSymCall);
        boolean emergency = a == Advice.EMERGENCY;
        call.setVisibility(emergency ? View.VISIBLE : View.GONE);
        call.setText(getString(R.string.call_emergency_n, getString(R.string.emergency_number)));
        call.setOnClickListener(v -> Actions.dial(this, getString(R.string.emergency_number)));
        findViewById(R.id.btnSymHospital).setVisibility(a == Advice.MILD ? View.GONE : View.VISIBLE);
        View result = findViewById(R.id.symResult);
        result.setVisibility(View.VISIBLE);
        result.post(() -> result.requestRectangleOnScreen(new android.graphics.Rect(0, 0, result.getWidth(), result.getHeight()), false));
    }
}
