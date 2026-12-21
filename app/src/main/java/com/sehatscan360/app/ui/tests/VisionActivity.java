package com.sehatscan360.app.ui.tests;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.ChipGroup;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ui.common.TumblingEView;
import com.sehatscan360.app.ui.scan.ScanResultDialog;

import org.json.JSONObject;

import java.util.Random;

/**
 * Tumbling E chart at about 50 cm. The letter is drawn at a real size in millimetres (5 arcminutes
 * for 20/20 at 50 cm), so the levels mean roughly 20/200 down to 20/20. It is still a screen
 * self-check, not a calibrated clinical chart. Four tries per level, three right answers pass it.
 */
public class VisionActivity extends AppCompatActivity {
    private static final int[] DEN = {200, 100, 70, 50, 40, 30, 25, 20};
    private static final double MM_FOR_20_20 = 0.727; // 5 arcmin at 50 cm
    private static final int TRIES = 4, NEED = 3;
    // direction index: 0 opens right, 1 down, 2 left, 3 up
    private final Random random = new Random();
    private TumblingEView eView;
    private TextView tvLevel;
    private ChipGroup chips;
    private int level, tries, right, wrong, answer = -1, passed;
    private boolean finished;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vision);
        eView = findViewById(R.id.eView);
        tvLevel = findViewById(R.id.tvVisionLevel);
        chips = findViewById(R.id.eyeChips);
        findViewById(R.id.btnBackTest).setOnClickListener(v -> finish());
        findViewById(R.id.btnRightDir).setOnClickListener(v -> answer(0));
        findViewById(R.id.btnDown).setOnClickListener(v -> answer(1));
        findViewById(R.id.btnLeftDir).setOnClickListener(v -> answer(2));
        findViewById(R.id.btnUp).setOnClickListener(v -> answer(3));
        findViewById(R.id.btnCant).setOnClickListener(v -> answer(-2));
        restart();
    }

    private void restart() {
        level = 0; tries = 0; right = 0; wrong = 0; passed = 0; finished = false; answer = -1;
        showNext();
    }

    private void showNext() {
        int next;
        do { next = random.nextInt(4); } while (next == answer);
        answer = next;
        eView.set((float) (MM_FOR_20_20 * DEN[level] / 20.0), answer);
        tvLevel.setText(getString(R.string.vision_level, level + 1) + "  \u00b7  20/" + DEN[level]);
    }

    private void answer(int chosen) {
        if (finished) return;
        tries++;
        if (chosen == answer) right++; else wrong++;
        if (right >= NEED) {                       // level passed
            passed = level + 1;
            level++;
            tries = 0; right = 0; wrong = 0;
            if (level >= DEN.length) { endTest(); return; }
        } else if (wrong > TRIES - NEED || tries >= TRIES) {   // level failed
            endTest();
            return;
        }
        showNext();
    }

    private String acuity(int p) { return p == 0 ? getString(R.string.vision_worse) : "20/" + DEN[p - 1]; }

    private String eye() {
        int id = chips.getCheckedChipId();
        return id == R.id.eyeRight ? "right" : id == R.id.eyeLeft ? "left" : "both";
    }

    private void endTest() {
        finished = true;
        final int score = passed;
        final String eye = eye();
        final String level2 = score >= 6 ? "green" : "amber";
        ScanResultDialog.Extras ex = new ScanResultDialog.Extras();
        ex.edges = new float[]{0, 6, 8};
        ex.colorRes = new int[]{R.color.status_amber, R.color.status_green};
        ex.value = score;
        ex.bigCaption = getString(R.string.vision_caption);
        ex.tips = getResources().getStringArray("green".equals(level2) ? R.array.tips_vision_good : R.array.tips_vision_low);
        ex.details = new String[][]{
                {getString(R.string.detail_level), score + " / 8"},
                {getString(R.string.vision_acuity), acuity(score)},
                {getString(R.string.detail_eye), eyeLabel(eye)}};
        ScanResultDialog.show(this, acuity(score), getString(R.string.vision_label) + " \u00b7 "
                        + getString("green".equals(level2) ? R.string.status_green : R.string.status_amber),
                level2, getString("green".equals(level2) ? R.string.vision_msg_good : R.string.vision_msg_low, score),
                100, getString(R.string.vision_label) + ": " + score + "/8", ex, new ScanResultDialog.Callback() {
                    @Override public void onSave(String note) {
                        try {
                            JSONObject m = new JSONObject();
                            m.put("level", score);
                            m.put("acuity", acuity(score));
                            m.put("eye", eye);
                            ScanRepo.saveNew(VisionActivity.this, "vision", m, level2, 100, note);
                            Toast.makeText(VisionActivity.this, R.string.scan_saved, Toast.LENGTH_SHORT).show();
                        } catch (Exception ignored) { }
                        VisionActivity.this.finish();
                    }
                    @Override public void onRetake() { restart(); }
                });
    }

    private String eyeLabel(String eye) {
        return getString("right".equals(eye) ? R.string.vision_right : "left".equals(eye) ? R.string.vision_left
                : R.string.vision_both);
    }
}
