package com.sehatscan360.app.ui.tools;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.DietGuide;
import com.sehatscan360.app.ui.common.CardUi;
import com.sehatscan360.app.util.Prefs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Diet chart: choose your allergies and conditions, get foods to eat, to avoid, hidden sources, halal notes and a day plan. */
public class DietActivity extends AppCompatActivity {
    private final Map<String, Chip> allergyChips = new LinkedHashMap<>(), condChips = new LinkedHashMap<>();
    private MaterialSwitch swHalal;
    private LinearLayout out;
    private int planSeed;

    static Set<String> load(android.content.Context c, String key) {
        String s = Prefs.str(c, key);
        Set<String> r = new HashSet<>();
        if (!s.isEmpty()) r.addAll(Arrays.asList(s.split(",")));
        return r;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        ((android.widget.TextView) findViewById(R.id.tvCTitle)).setText(R.string.diet_title);
        ((android.widget.TextView) findViewById(R.id.tvCIntro)).setText(R.string.diet_intro);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        LinearLayout root = findViewById(R.id.cContent);

        Set<String> savedA = load(this, "diet_allergies"), savedC = load(this, "diet_conditions");
        CardUi.sectionLabel(this, root, getString(R.string.diet_allergies));
        ChipGroup ga = new ChipGroup(this);
        root.addView(ga);
        for (String a : DietGuide.ALLERGENS) allergyChips.put(a, CardUi.toggle(this, ga, DietGuide.label(a), savedA.contains(a)));
        CardUi.sectionLabel(this, root, getString(R.string.diet_conditions));
        ChipGroup gc = new ChipGroup(this);
        root.addView(gc);
        for (String c : DietGuide.CONDITIONS) condChips.put(c, CardUi.toggle(this, gc, DietGuide.label(c), savedC.contains(c)));

        swHalal = new MaterialSwitch(this);
        swHalal.setText(R.string.diet_halal);
        swHalal.setChecked(!"0".equals(Prefs.str(this, "diet_halal")));
        root.addView(swHalal);
        android.widget.Button btnLabel = CardUi.button(this, root, getString(R.string.label_title), true);
        btnLabel.setOnClickListener(v -> startActivity(new Intent(this, IngredientActivity.class)));

        out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        root.addView(out);

        for (Chip c : allergyChips.values()) c.setOnCheckedChangeListener((b, on) -> changed());
        for (Chip c : condChips.values()) c.setOnCheckedChangeListener((b, on) -> changed());
        swHalal.setOnCheckedChangeListener((b, on) -> changed());
        render();
    }

    private Set<String> selected(Map<String, Chip> m) {
        Set<String> s = new HashSet<>();
        for (Map.Entry<String, Chip> e : m.entrySet()) if (e.getValue().isChecked()) s.add(e.getKey());
        return s;
    }

    private void changed() {
        Prefs.put(this, "diet_allergies", join(selected(allergyChips)));
        Prefs.put(this, "diet_conditions", join(selected(condChips)));
        Prefs.put(this, "diet_halal", swHalal.isChecked() ? "1" : "0");
        render();
    }

    private static String join(Set<String> s) { return android.text.TextUtils.join(",", s); }

    private static String roleName(String r) {
        switch (r) {
            case "carb": return "Roti, rice and grains";
            case "protein": return "Protein (meat, fish, egg, daal)";
            case "dairy": return "Dairy";
            case "veg": return "Vegetables";
            case "fruit": return "Fruit";
            case "nut": return "Nuts and seeds";
            case "snack": return "Snacks";
            case "treat": return "Sweets and treats";
            case "drink": return "Drinks";
            default: return "Fats";
        }
    }

    private void render() {
        out.removeAllViews();
        Set<String> allergies = selected(allergyChips), conds = selected(condChips);
        List<DietGuide.Verdict> all = DietGuide.evaluate(allergies, conds);

        if (!allergies.isEmpty()) {
            CardUi.card(this, out, getString(R.string.diet_allergy_alert_title), getString(R.string.diet_allergy_alert), R.color.status_red);
        }

        // best choices
        StringBuilder best = new StringBuilder();
        for (DietGuide.Verdict v : all) if (v.good) best.append("\u2022 ").append(v.food.name()).append('\n');
        if (best.length() > 0) CardUi.card(this, out, getString(R.string.diet_best), best.toString().trim(), R.color.status_green);

        // safe by role
        Map<String, StringBuilder> byRole = new LinkedHashMap<>();
        for (String r : new String[]{"carb", "protein", "dairy", "veg", "fruit", "nut", "snack", "treat", "drink", "fat"}) byRole.put(r, new StringBuilder());
        StringBuilder avoid = new StringBuilder();
        for (DietGuide.Verdict v : all) {
            if (v.avoid) {
                List<String> why = new ArrayList<>();
                for (String id : v.reasons) why.add(DietGuide.label(id));
                avoid.append("\u2022 ").append(v.food.name()).append("  \u2192  ").append(android.text.TextUtils.join(", ", why)).append('\n');
            } else {
                byRole.get(v.food.role).append("\u2022 ").append(v.food.name()).append('\n');
            }
        }
        if (avoid.length() > 0) CardUi.card(this, out, getString(R.string.diet_avoid), avoid.toString().trim(), R.color.status_red);
        CardUi.sectionLabel(this, out, getString(R.string.diet_safe));
        for (Map.Entry<String, StringBuilder> e : byRole.entrySet()) {
            if (e.getValue().length() > 0) CardUi.card(this, out, roleName(e.getKey()), e.getValue().toString().trim(), 0);
        }

        // hidden sources
        if (!allergies.isEmpty()) {
            CardUi.sectionLabel(this, out, getString(R.string.diet_hidden));
            for (String a : DietGuide.ALLERGENS) {
                if (allergies.contains(a)) CardUi.card(this, out, DietGuide.label(a), DietGuide.hiddenSources(a), 0);
            }
        }
        if (swHalal.isChecked()) {
            CardUi.sectionLabel(this, out, getString(R.string.diet_halal_title));
            CardUi.card(this, out, getString(R.string.diet_halal_head), getString(R.string.diet_halal_body), 0);
        }

        // plan
        CardUi.sectionLabel(this, out, getString(R.string.diet_plan));
        String[] names = {getString(R.string.meal_breakfast), getString(R.string.meal_lunch), getString(R.string.meal_snack), getString(R.string.meal_dinner)};
        List<List<DietGuide.Food>> plan = DietGuide.plan(allergies, conds, planSeed);
        for (int i = 0; i < plan.size(); i++) {
            StringBuilder sb = new StringBuilder();
            for (DietGuide.Food f : plan.get(i)) sb.append("\u2022 ").append(f.name()).append('\n');
            CardUi.card(this, out, names[i], sb.length() == 0 ? getString(R.string.diet_no_option) : sb.toString().trim(), 0);
        }
        android.widget.Button next = CardUi.button(this, out, getString(R.string.diet_next_plan), true);
        next.setOnClickListener((View v) -> { planSeed++; render(); });
        CardUi.card(this, out, null, getString(R.string.diet_footer), 0);
    }
}
