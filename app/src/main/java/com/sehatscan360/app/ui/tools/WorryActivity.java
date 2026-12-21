package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.CardUi;
import com.sehatscan360.app.util.Prefs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;

/** Worry journal: a short CBT-style exercise (facts, likely outcome, control, one small step). Stays on this phone. */
public class WorryActivity extends AppCompatActivity {
    private static final String KEY = "worries";
    private EditText w1, w2, w3, w5;
    private ChipGroup control;
    private LinearLayout out, past;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvCTitle)).setText(R.string.wj_title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(R.string.wj_intro);
        LinearLayout root = findViewById(R.id.cContent);

        w1 = box(root, R.string.wj_q1, true);
        w2 = box(root, R.string.wj_q2, false);
        w3 = box(root, R.string.wj_q3, false);
        CardUi.sectionLabel(this, root, getString(R.string.wj_q4));
        control = new ChipGroup(this);
        control.setSingleSelection(true);
        control.setSelectionRequired(true);
        int[] labels = {R.string.wj_yes, R.string.wj_part, R.string.wj_no};
        for (int i = 0; i < 3; i++) {
            Chip c = new Chip(this);
            c.setText(labels[i]);
            c.setCheckable(true);
            c.setId(6000 + i);
            control.addView(c);
            if (i == 1) c.setChecked(true);
        }
        root.addView(control);
        w5 = box(root, R.string.wj_q5, false);

        android.widget.Button save = CardUi.button(this, root, getString(R.string.wj_save), false);
        save.setOnClickListener(v -> save());
        out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        root.addView(out);
        CardUi.sectionLabel(this, root, getString(R.string.wj_past));
        past = new LinearLayout(this);
        past.setOrientation(LinearLayout.VERTICAL);
        root.addView(past);
        renderPast();
    }

    private EditText box(LinearLayout root, int label, boolean first) {
        CardUi.sectionLabel(this, root, getString(label));
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setMinLines(first ? 2 : 1);
        e.setMaxLines(5);
        e.setGravity(android.view.Gravity.TOP);
        root.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    private static String clip(String s) {
        s = s.trim();
        return s.length() > 300 ? s.substring(0, 300) : s;
    }

    private void save() {
        String a = clip(w1.getText().toString());
        if (a.isEmpty()) { Toast.makeText(this, R.string.wj_need, Toast.LENGTH_SHORT).show(); return; }
        int ctl = control.getCheckedChipId() - 6000;
        try {
            JSONArray arr = list();
            JSONArray n = new JSONArray();
            n.put(new JSONObject().put("d", LocalDate.now().toString()).put("w", a)
                    .put("e", clip(w2.getText().toString())).put("o", clip(w3.getText().toString()))
                    .put("c", ctl).put("s", clip(w5.getText().toString())));
            for (int i = 0; i < Math.min(arr.length(), 29); i++) n.put(arr.get(i));
            Prefs.put(this, KEY, n.toString());
        } catch (Exception ignored) { }
        out.removeAllViews();
        int plan = ctl == 0 ? R.string.wj_plan_yes : ctl == 1 ? R.string.wj_plan_part : R.string.wj_plan_no;
        CardUi.card(this, out, getString(R.string.wj_plan), getString(plan),
                ctl == 0 ? R.color.status_green : ctl == 1 ? R.color.status_amber : 0);
        w1.setText(""); w2.setText(""); w3.setText(""); w5.setText("");
        renderPast();
    }

    private JSONArray list() {
        try { return new JSONArray(Prefs.str(this, KEY).isEmpty() ? "[]" : Prefs.str(this, KEY)); }
        catch (Exception e) { return new JSONArray(); }
    }

    private void renderPast() {
        past.removeAllViews();
        JSONArray arr = list();
        if (arr.length() == 0) { CardUi.card(this, past, null, getString(R.string.wj_none), 0); return; }
        for (int i = 0; i < arr.length(); i++) {
            final int idx = i;
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            StringBuilder b = new StringBuilder();
            if (!o.optString("e").isEmpty()) b.append(getString(R.string.wj_q2)).append("\n").append(o.optString("e")).append("\n\n");
            if (!o.optString("o").isEmpty()) b.append(getString(R.string.wj_q3)).append("\n").append(o.optString("o")).append("\n\n");
            if (!o.optString("s").isEmpty()) b.append(getString(R.string.wj_q5)).append("\n").append(o.optString("s"));
            LinearLayout c = CardUi.card(this, past, o.optString("d") + ": " + o.optString("w"), b.toString().trim(), 0);
            android.widget.Button del = CardUi.button(this, c, getString(R.string.wj_delete), true);
            del.setOnClickListener(v -> {
                try {
                    JSONArray cur = list(), keep = new JSONArray();
                    for (int k = 0; k < cur.length(); k++) if (k != idx) keep.put(cur.get(k));
                    Prefs.put(this, KEY, keep.toString());
                } catch (Exception ignored) { }
                renderPast();
            });
        }
    }
}
