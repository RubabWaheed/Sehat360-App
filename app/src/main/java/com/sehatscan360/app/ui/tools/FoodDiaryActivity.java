package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.DietAnalyzer;
import com.sehatscan360.app.ml.DietGuide;
import com.sehatscan360.app.ui.common.CardUi;
import com.sehatscan360.app.ui.common.ScoreRingView;
import com.sehatscan360.app.util.Prefs;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Daily food diary: tick what you ate for each meal, then see a score, warnings for your allergies and conditions,
 * tips for tomorrow, and a plain-words outlook. Stored on this phone only.
 */
public class FoodDiaryActivity extends AppCompatActivity {
    private static final String[] SLOTS = {"B", "L", "S", "D"};
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);

    private LinearLayout out;
    private LocalDate day = LocalDate.now();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        ((TextView) findViewById(R.id.tvCTitle)).setText(R.string.fd_title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(R.string.fd_intro);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        out = findViewById(R.id.cContent);
        render();
    }

    // ------------------------------------------------------------------ storage ("B:roti,B:egg,L:daal")

    private String key(LocalDate d) { return "diary_" + d; }

    static Map<String, List<String>> load(android.content.Context c, LocalDate d) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (String s : SLOTS) m.put(s, new ArrayList<>());
        String raw = Prefs.str(c, "diary_" + d);
        if (!raw.isEmpty()) {
            for (String part : raw.split(",")) {
                int i = part.indexOf(':');
                if (i > 0 && m.containsKey(part.substring(0, i))) m.get(part.substring(0, i)).add(part.substring(i + 1));
            }
        }
        return m;
    }

    private void save(Map<String, List<String>> m) {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : m.entrySet()) for (String id : e.getValue()) parts.add(e.getKey() + ":" + id);
        Prefs.put(this, key(day), String.join(",", parts));
    }

    // ------------------------------------------------------------------ screen

    private String slotName(String s) {
        switch (s) {
            case "B": return getString(R.string.meal_breakfast);
            case "L": return getString(R.string.meal_lunch);
            case "S": return getString(R.string.meal_snack);
            default: return getString(R.string.meal_dinner);
        }
    }

    private void render() {
        out.removeAllViews();
        Map<String, List<String>> meals = load(this, day);
        Set<String> allergies = DietActivity.load(this, "diet_allergies"), conds = DietActivity.load(this, "diet_conditions");

        // date row
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.Button prev = new android.widget.Button(this, null, 0, com.google.android.material.R.style.Widget_Material3_Button_TextButton);
        prev.setText("\u25C0");
        android.widget.Button next = new android.widget.Button(this, null, 0, com.google.android.material.R.style.Widget_Material3_Button_TextButton);
        next.setText("\u25B6");
        boolean isToday = day.equals(LocalDate.now());
        next.setEnabled(!isToday);
        TextView title = new TextView(this);
        title.setText(isToday ? getString(R.string.fd_today) + "  \u00B7  " + day.format(DF) : day.format(DF));
        title.setGravity(Gravity.CENTER);
        title.setTextSize(15);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(CardUi.colorAttr(this, com.google.android.material.R.attr.colorOnSurface));
        row.addView(prev);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(next);
        out.addView(row);
        prev.setOnClickListener(v -> { day = day.minusDays(1); render(); });
        next.setOnClickListener(v -> { day = day.plusDays(1); render(); });

        if (!allergies.isEmpty() || !conds.isEmpty()) {
            CardUi.card(this, out, null, getString(R.string.fd_uses_profile), 0);
        } else {
            CardUi.card(this, out, null, getString(R.string.fd_set_profile), 0);
        }

        List<String> all = new ArrayList<>();
        for (String slot : SLOTS) {
            List<String> ids = meals.get(slot);
            all.addAll(ids);
            StringBuilder sb = new StringBuilder();
            for (String id : ids) for (DietGuide.Food f : DietGuide.foods()) if (f.id.equals(id)) sb.append("\u2022 ").append(f.name()).append('\n');
            LinearLayout card = CardUi.card(this, out, slotName(slot), sb.length() == 0 ? getString(R.string.fd_nothing) : sb.toString().trim(), 0);
            android.widget.Button add = CardUi.button(this, card, getString(R.string.fd_add), true);
            add.setOnClickListener(v -> pick(slot, meals));
        }

        // analysis
        int glasses = isToday ? Prefs.waterToday(this) : 0, goal = isToday ? Math.max(1, Prefs.waterGoal(this)) : 0;
        DietAnalyzer.Report r = DietAnalyzer.analyze(all, allergies, conds, glasses, goal);
        CardUi.sectionLabel(this, out, getString(R.string.fd_analysis));
        if (all.isEmpty()) {
            CardUi.card(this, out, null, DietAnalyzer.outlook("none"), 0);
        } else {
            LinearLayout card = CardUi.card(this, out, getString(R.string.fd_score, r.score), DietAnalyzer.outlook(r.band),
                    "great".equals(r.band) ? R.color.status_green : "ok".equals(r.band) ? R.color.status_amber : R.color.status_red);
            ScoreRingView ring = new ScoreRingView(this, null);
            ring.setScore(r.score);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(CardUi.dp(this, 96), CardUi.dp(this, 96));
            lp.topMargin = CardUi.dp(this, 10);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            card.addView(ring, lp);
            String counts = getString(R.string.fd_counts, r.vegServings, r.fruitServings, r.proteinServings, r.treats);
            CardUi.card(this, out, getString(R.string.fd_today_counts), counts, 0);
            if (!r.alerts.isEmpty()) CardUi.card(this, out, getString(R.string.fd_alerts), String.join("\n", r.alerts) + "\n\n" + getString(R.string.fd_alerts_note), R.color.status_red);
            if (!r.warnings.isEmpty()) CardUi.card(this, out, getString(R.string.fd_warnings), String.join("\n", r.warnings), R.color.status_amber);
            if (!r.goods.isEmpty()) CardUi.card(this, out, getString(R.string.fd_goods), "\u2022 " + String.join("\n\u2022 ", r.goods), R.color.status_green);
            CardUi.card(this, out, getString(R.string.fd_tips), "\u2022 " + String.join("\n\u2022 ", r.tips), 0);
        }
        week(allergies, conds);
        CardUi.card(this, out, null, getString(R.string.fd_footer), 0);
    }

    private void week(Set<String> allergies, Set<String> conds) {
        int sum = 0, n = 0;
        StringBuilder sb = new StringBuilder();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = LocalDate.now().minusDays(i);
            Map<String, List<String>> m = load(this, d);
            List<String> ids = new ArrayList<>();
            for (List<String> l : m.values()) ids.addAll(l);
            if (ids.isEmpty()) { sb.append(d.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH))).append(": \u2014\n"); continue; }
            DietAnalyzer.Report r = DietAnalyzer.analyze(ids, allergies, conds, 0, 0);
            sum += r.score;
            n++;
            sb.append(d.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH))).append(": ").append(r.score).append('\n');
        }
        CardUi.sectionLabel(this, out, getString(R.string.fd_week));
        CardUi.card(this, out, n == 0 ? getString(R.string.fd_week_none) : getString(R.string.fd_week_avg, sum / n, n), sb.toString().trim(), 0);
    }

    private void pick(String slot, Map<String, List<String>> meals) {
        List<DietGuide.Food> options = new ArrayList<>();
        for (DietGuide.Food f : DietGuide.foods()) if (f.slots.contains(slot)) options.add(f);
        String[] names = new String[options.size()];
        boolean[] checked = new boolean[options.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = options.get(i).name();
            checked[i] = meals.get(slot).contains(options.get(i).id);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(slotName(slot))
                .setMultiChoiceItems(names, checked, (d, which, on) -> checked[which] = on)
                .setPositiveButton(R.string.save, (d, w) -> {
                    List<String> ids = new ArrayList<>();
                    for (int i = 0; i < checked.length; i++) if (checked[i]) ids.add(options.get(i).id);
                    meals.put(slot, ids);
                    save(meals);
                    render();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
