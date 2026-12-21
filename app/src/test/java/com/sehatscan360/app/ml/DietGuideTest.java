package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DietGuideTest {
    private static Set<String> s(String... a) { return new HashSet<>(Arrays.asList(a)); }

    private static DietGuide.Verdict v(List<DietGuide.Verdict> l, String id) {
        for (DietGuide.Verdict x : l) if (x.food.id.equals(id)) return x;
        throw new AssertionError(id);
    }

    @Test public void allergiesExcludeFoods() {
        List<DietGuide.Verdict> l = DietGuide.evaluate(s("peanut", "milk"), s());
        assertTrue(v(l, "peanuts").avoid);
        assertTrue(v(l, "dahi").avoid);
        assertTrue(v(l, "naan").avoid);
        assertFalse(v(l, "daal").avoid);
        assertTrue(v(l, "dahi").reasons.contains("milk"));
    }

    @Test public void conditionsAndGoodChoices() {
        List<DietGuide.Verdict> l = DietGuide.evaluate(s(), s("diabetes"));
        assertTrue(v(l, "mango").avoid);
        assertTrue(v(l, "karela").good);
        assertFalse(v(l, "karela").avoid);
    }

    @Test public void planNeverUsesUnsafeFood() {
        Set<String> a = s("gluten", "milk", "egg", "peanut", "treenut");
        Set<String> c = s("diabetes", "cholesterol");
        for (int seed = 0; seed < 10; seed++) {
            for (List<DietGuide.Food> meal : DietGuide.plan(a, c, seed)) {
                assertFalse(meal.isEmpty());
                for (DietGuide.Food f : meal) {
                    for (String al : f.allergens) assertFalse(f.id, a.contains(al));
                    for (String co : f.avoidFor) assertFalse(f.id, c.contains(co));
                }
            }
        }
    }

    @Test public void ingredientChecker() {
        DietGuide.CheckResult r = DietGuide.check("Wheat flour, sugar, gelatin, E471, soya lecithin. May contain peanuts and milk.");
        assertTrue(r.contains.contains("gluten"));
        assertTrue(r.contains.contains("soy"));
        assertTrue(r.traces.contains("peanut"));
        assertTrue(r.traces.contains("milk"));
        assertFalse(r.contains.contains("peanut"));
        assertTrue(r.doubtful.contains("gelatin"));
        assertTrue(r.doubtful.contains("e471"));
        assertTrue(r.haram.isEmpty());
        assertTrue(DietGuide.check("Pork sausage, wine vinegar").haram.contains("pork"));
        assertTrue(DietGuide.check("Eggs, almonds").contains.containsAll(Arrays.asList("egg", "treenut")));
        assertEquals(0, DietGuide.check("water, salt, rice").contains.size());
        assertFalse(DietGuide.check("tilapia fillet").contains.contains("sesame")); // "til" is a whole-word match only
    }
}
