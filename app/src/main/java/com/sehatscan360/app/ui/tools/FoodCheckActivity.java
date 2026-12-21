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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.FoodClassifier;
import com.sehatscan360.app.ui.common.CardUi;
import com.sehatscan360.app.util.Prefs;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * "Check my food": type anything you ate or drank (English or Roman Urdu), choose the portion, and get a
 * verdict with the reason, what to eat instead and what to do now. Entries for today are kept on this phone.
 */
public class FoodCheckActivity extends AppCompatActivity {
    private static final String[] QUICK = {"Samosa", "Burger", "Pizza", "Pepsi", "Biryani", "Chips", "Gulab jamun", "French fries",
            "Chai with sugar", "Nihari", "Paratha", "Ice cream", "Apple", "Daal", "Salad"};

    private LinearLayout root, verdictBox, logBox;
    private EditText input;
    private ChipGroup portion;
    private Set<String> conditions;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        ((TextView) findViewById(R.id.tvCTitle)).setText(R.string.fc_title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(R.string.fc_intro);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        root = findViewById(R.id.cContent);
        conditions = DietActivity.load(this, "diet_conditions");

        input = new EditText(this);
        input.setHint(R.string.fc_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = CardUi.dp(this, 14);
        root.addView(input, lp);

        CardUi.sectionLabel(this, root, getString(R.string.fc_portion));
        portion = new ChipGroup(this);
        portion.setSingleSelection(true);
        portion.setSelectionRequired(true);
        String[] p = {getString(R.string.fc_small), getString(R.string.fc_normal), getString(R.string.fc_large)};
        for (int i = 0; i < p.length; i++) {
            Chip c = new Chip(this);
            c.setText(p[i]);
            c.setCheckable(true);
            c.setId(1100 + i);
            portion.addView(c);
            if (i == 1) c.setChecked(true);
        }
        root.addView(portion);

        android.widget.Button check = CardUi.button(this, root, getString(R.string.fc_check), false);
        check.setOnClickListener(v -> submit(input.getText().toString()));

        CardUi.sectionLabel(this, root, getString(R.string.fc_quick));
        ChipGroup quick = new ChipGroup(this);
        for (String q : QUICK) {
            Chip c = new Chip(this);
            c.setText(q);
            c.setOnClickListener(v -> { input.setText(q); input.setSelection(q.length()); });
            quick.addView(c);
        }
        root.addView(quick);

        verdictBox = new LinearLayout(this);
        verdictBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(verdictBox);

        CardUi.sectionLabel(this, root, getString(R.string.fc_today));
        logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(logBox);
        renderLog();
    }

    private int portionIndex() { return Math.max(0, Math.min(2, portion.getCheckedChipId() - 1100)); }

    private String key() { return "custom_" + LocalDate.now(); }

    private static String clean(String s) { return s.replace('|', ' ').replace(';', ' ').replace('\n', ' ').trim(); }

    private void submit(String raw) {
        String name = clean(raw);
        if (name.length() < 2) { Toast.makeText(this, R.string.fc_need, Toast.LENGTH_SHORT).show(); return; }
        if (name.length() > 50) name = name.substring(0, 50);
        String cat = FoodClassifier.categoryOf(name);
        final String fname = name;
        if (cat != null) { addEntry(fname, cat); return; }
        String[] labels = new String[FoodClassifier.PICKABLE.length];
        for (int i = 0; i < labels.length; i++) labels[i] = FoodClassifier.categoryLabel(FoodClassifier.PICKABLE[i]);
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.fc_unknown, name))
                .setItems(labels, (d, which) -> addEntry(fname, FoodClassifier.PICKABLE[which]))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void addEntry(String name, String cat) {
        int por = portionIndex();
        FoodClassifier.Verdict v = FoodClassifier.judge(name, cat, por, conditions);
        String raw = Prefs.str(this, key());
        Prefs.put(this, key(), (raw.isEmpty() ? "" : raw + ";") + name + "|" + cat + "|" + por);
        show(v, true);
        input.setText("");
        renderLog();
    }

    private static int color(int level) {
        return level < 0 ? R.color.status_red : level == 0 ? R.color.status_amber : R.color.status_green;
    }

    private void show(FoodClassifier.Verdict v, boolean scroll) {
        verdictBox.removeAllViews();
        String icon = v.level < 0 ? "Should not have: " : v.level == 0 ? "Limit: " : "Good: ";
        LinearLayout c = CardUi.card(this, verdictBox, icon + v.name + " (" + v.label + ")", v.headline, color(v.level));
        c.addView(new View(this), new LinearLayout.LayoutParams(1, CardUi.dp(this, 4)));
        CardUi.text(this, c, getString(R.string.fc_type, FoodClassifier.categoryLabel(v.category)), 12, false, com.google.android.material.R.attr.colorOnSurfaceVariant, false);
        if (!v.why.isEmpty()) CardUi.card(this, verdictBox, getString(R.string.fc_why), bullets(v.why), 0);
        if (!v.instead.isEmpty()) CardUi.card(this, verdictBox, getString(R.string.fc_instead), bullets(v.instead), R.color.status_green);
        if (!v.afterwards.isEmpty()) CardUi.card(this, verdictBox, getString(R.string.fc_after), bullets(v.afterwards), 0);
        if (scroll) {
            verdictBox.post(() -> {
                View p = (View) root.getParent();
                if (p instanceof android.widget.ScrollView) {
                    ((android.widget.ScrollView) p).smoothScrollTo(0, root.getTop() + verdictBox.getTop() - CardUi.dp(this, 60));
                }
            });
        }
    }

    private static String bullets(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String s : l) sb.append("\u2022 ").append(s).append('\n');
        return sb.toString().trim();
    }

    private void renderLog() {
        logBox.removeAllViews();
        String raw = Prefs.str(this, key());
        List<FoodClassifier.Verdict> list = new ArrayList<>();
        if (raw.isEmpty()) {
            CardUi.card(this, logBox, null, getString(R.string.fc_none), 0);
            return;
        }
        String[] items = raw.split(";");
        for (int i = 0; i < items.length; i++) {
            String[] f = items[i].split("\\|");
            if (f.length < 3) continue;
            int por;
            try { por = Integer.parseInt(f[2]); } catch (NumberFormatException e) { por = 1; }
            FoodClassifier.Verdict v = FoodClassifier.judge(f[0], f[1], por, conditions);
            list.add(v);
            final int idx = i;
            LinearLayout row = CardUi.card(this, logBox, v.name + " (" + new String[]{"small", "normal", "large"}[Math.max(0, Math.min(2, por))] + ")",
                    v.label + ": " + v.headline, color(v.level));
            row.setOnClickListener(x -> show(v, true));
            android.widget.Button del = CardUi.button(this, row, getString(R.string.med_delete), true);
            del.setOnClickListener(x -> {
                List<String> keep = new ArrayList<>(java.util.Arrays.asList(items));
                keep.remove(idx);
                Prefs.put(this, key(), String.join(";", keep));
                renderLog();
            });
        }
        CardUi.card(this, logBox, getString(R.string.fc_summary), FoodClassifier.daySummary(list), 0);
    }
}
