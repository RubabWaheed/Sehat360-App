package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.DietGuide;
import com.sehatscan360.app.ui.common.CardUi;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Paste or type the ingredient list from a package: flags your allergens and halal-doubtful ingredients. */
public class IngredientActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        ((android.widget.TextView) findViewById(R.id.tvCTitle)).setText(R.string.label_title);
        ((android.widget.TextView) findViewById(R.id.tvCIntro)).setText(R.string.label_intro);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        LinearLayout root = findViewById(R.id.cContent);
        Set<String> mine = DietActivity.load(this, "diet_allergies");

        EditText et = new EditText(this);
        et.setHint(R.string.label_hint);
        et.setMinLines(4);
        et.setGravity(android.view.Gravity.TOP);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = CardUi.dp(this, 14);
        root.addView(et, lp);
        if (!mine.isEmpty()) {
            List<String> l = new ArrayList<>();
            for (String a : mine) l.add(DietGuide.label(a));
            CardUi.card(this, root, getString(R.string.label_my_allergies), android.text.TextUtils.join("\n", l), 0);
        }
        LinearLayout out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        android.widget.Button go = CardUi.button(this, root, getString(R.string.label_check), false);
        root.addView(out);
        go.setOnClickListener(v -> show(out, et.getText().toString(), mine));
    }

    private void show(LinearLayout out, String text, Set<String> mine) {
        out.removeAllViews();
        if (text.trim().length() < 3) {
            CardUi.card(this, out, null, getString(R.string.label_empty), 0);
            return;
        }
        DietGuide.CheckResult r = DietGuide.check(text);
        List<String> danger = new ArrayList<>(), other = new ArrayList<>(), trace = new ArrayList<>();
        for (String a : r.contains) (mine.contains(a) ? danger : other).add(DietGuide.label(a));
        for (String a : r.traces) trace.add(DietGuide.label(a) + (mine.contains(a) ? "  (YOUR ALLERGY)" : ""));
        if (!danger.isEmpty()) {
            CardUi.card(this, out, getString(R.string.label_danger), android.text.TextUtils.join("\n", danger) + "\n\n" + getString(R.string.label_danger_note), R.color.status_red);
        } else if (!mine.isEmpty()) {
            CardUi.card(this, out, getString(R.string.label_none_mine), getString(R.string.label_none_mine_note), R.color.status_green);
        }
        if (!other.isEmpty()) CardUi.card(this, out, getString(R.string.label_other), android.text.TextUtils.join("\n", other), R.color.status_amber);
        if (!trace.isEmpty()) CardUi.card(this, out, getString(R.string.label_trace), android.text.TextUtils.join("\n", trace), R.color.status_amber);
        // halal
        if (!r.haram.isEmpty()) {
            CardUi.card(this, out, getString(R.string.label_haram), android.text.TextUtils.join(", ", r.haram), R.color.status_red);
        } else if (!r.doubtful.isEmpty()) {
            CardUi.card(this, out, getString(R.string.label_doubtful), android.text.TextUtils.join(", ", r.doubtful) + "\n\n" + getString(R.string.label_doubtful_note), R.color.status_amber);
        } else {
            CardUi.card(this, out, getString(R.string.label_halal_ok), getString(R.string.label_halal_ok_note), R.color.status_green);
        }
        CardUi.card(this, out, null, getString(R.string.label_footer), 0);
    }
}
