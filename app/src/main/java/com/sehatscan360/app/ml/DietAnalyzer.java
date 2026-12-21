package com.sehatscan360.app.ml;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Scores one day of eating (from the food diary) against the person's allergies and conditions. Awareness only. Pure Java. */
public final class DietAnalyzer {
    public static final class Report {
        public int score, vegServings, fruitServings, proteinServings, treats, glassesShort;
        public String band = "low";                              // great, ok, low
        public final List<String> alerts = new ArrayList<>();    // allergens (most serious)
        public final List<String> warnings = new ArrayList<>();  // foods to limit for the person's conditions
        public final List<String> goods = new ArrayList<>();     // foods that help the person's conditions
        public final List<String> tips = new ArrayList<>();      // what to do next
    }

    private DietAnalyzer() {}

    private static DietGuide.Food byId(String id) {
        for (DietGuide.Food f : DietGuide.foods()) if (f.id.equals(id)) return f;
        return null;
    }

    public static Report analyze(List<String> foodIds, Set<String> allergies, Set<String> conds, int glasses, int goalGlasses) {
        Report r = new Report();
        Set<String> seen = new HashSet<>();
        double score = 40;
        int penaltyTreat = 0, penaltyCond = 0, bonusGood = 0, allergen = 0;
        for (String id : foodIds) {
            if (!seen.add(id)) continue;
            DietGuide.Food f = byId(id);
            if (f == null) continue;
            if (f.role.equals("veg")) r.vegServings++;
            if (f.role.equals("fruit")) r.fruitServings++;
            if (f.role.equals("protein") || f.id.equals("dahi") || f.id.equals("milk")) r.proteinServings++;
            if (f.role.equals("treat") || (f.role.equals("snack") && !f.goodFor.contains("weight"))) { r.treats++; penaltyTreat += 6; }
            for (String a : f.allergens) {
                if (allergies.contains(a)) { r.alerts.add(f.name() + " contains " + DietGuide.label(a)); allergen++; break; }
            }
            List<String> why = new ArrayList<>();
            for (String c : f.avoidFor) if (conds.contains(c)) why.add(DietGuide.label(c));
            if (!why.isEmpty()) { r.warnings.add(f.name() + ": limit for " + String.join(", ", why)); penaltyCond += 8; }
            else for (String c : f.goodFor) if (conds.contains(c)) { r.goods.add(f.name()); bonusGood += 4; break; }
        }
        score += Math.min(r.vegServings, 3) * 8 + Math.min(r.fruitServings, 2) * 5;
        score += r.proteinServings >= 2 ? 14 : r.proteinServings == 1 ? 10 : 0;
        double ratio = goalGlasses <= 0 ? 0 : Math.min(1.0, glasses / (double) goalGlasses);
        score += ratio * 10;
        r.glassesShort = Math.max(0, goalGlasses - glasses);
        score -= Math.min(18, penaltyTreat) + Math.min(24, penaltyCond);
        score += Math.min(12, bonusGood);
        score -= allergen * 20;
        r.score = (int) Math.max(0, Math.min(100, Math.round(score)));
        r.band = foodIds.isEmpty() ? "none" : r.score >= 75 ? "great" : r.score >= 55 ? "ok" : "low";

        if (foodIds.isEmpty()) return r;
        if (r.vegServings < 2) r.tips.add("Add 2 servings of sabzi or salad to lunch and dinner. Half your plate should be vegetables.");
        if (r.fruitServings < 1) r.tips.add("Have at least one fruit today (guava, apple, orange or papaya).");
        if (r.proteinServings == 0) r.tips.add("Add protein: daal, chana, egg, chicken, fish or dahi.");
        if (r.glassesShort > 0) r.tips.add("Drink " + r.glassesShort + " more glass(es) of water today.");
        if (r.treats >= 2) r.tips.add("Sweets and fried snacks were high. Keep them to once a day or less.");
        if (!r.warnings.isEmpty()) r.tips.add("Some foods do not suit your health conditions. Try the swaps in the diet chart.");
        if (r.tips.isEmpty()) r.tips.add("Keep this up. Eat slowly, stop before you are full, and walk 10 minutes after meals.");
        return r;
    }

    public static String outlook(String band) {
        switch (band) {
            case "great": return "A balanced day, MashaAllah. Days like this keep your energy, digestion, blood sugar and blood pressure steadier over time.";
            case "ok": return "A fair day. Small changes, like more vegetables and water, will make you feel lighter and more energetic.";
            case "low": return "This day will not help your health much. If most days look like this, expect tiredness, weight gain, acidity or higher sugar and blood pressure over time. Small steps today can change that.";
            default: return "Add what you ate to see how your day looks.";
        }
    }
}
