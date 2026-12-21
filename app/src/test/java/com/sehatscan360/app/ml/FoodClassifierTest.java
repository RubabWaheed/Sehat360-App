package com.sehatscan360.app.ml;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Collections;
import org.junit.Test;

public class FoodClassifierTest {
    @Test public void classifiesCommonFoods() {
        assertEquals(FoodClassifier.FIZZY, FoodClassifier.categoryOf("Pepsi"));
        assertEquals(FoodClassifier.FRIED, FoodClassifier.categoryOf("2 Samosa"));
        assertEquals(FoodClassifier.PROCESSED, FoodClassifier.categoryOf("cheese burger"));
        assertEquals(FoodClassifier.SWEET, FoodClassifier.categoryOf("gulab jamun"));
        assertEquals(FoodClassifier.HEAVY, FoodClassifier.categoryOf("Chicken biryani"));
        assertEquals(FoodClassifier.FRUITVEG, FoodClassifier.categoryOf("apple"));
        assertEquals(FoodClassifier.PROTEIN, FoodClassifier.categoryOf("daal chawal".replace("chawal", "")));
        assertNull(FoodClassifier.categoryOf("zzzz qqq"));
    }

    @Test public void junkIsAvoidAndHealthyIsGood() {
        FoodClassifier.Verdict a = FoodClassifier.judge("Pepsi", FoodClassifier.FIZZY, 1, Collections.emptySet());
        assertEquals(-1, a.level);
        assertFalse(a.why.isEmpty());
        assertFalse(a.instead.isEmpty());
        assertEquals(2, FoodClassifier.judge("apple", FoodClassifier.FRUITVEG, 1, Collections.emptySet()).level);
    }

    @Test public void conditionsMakeItStricter() {
        HashSet<String> dia = new HashSet<>(Arrays.asList("diabetes"));
        assertEquals(0, FoodClassifier.judge("cake", FoodClassifier.SWEET, 1, Collections.emptySet()).level);
        assertEquals(-1, FoodClassifier.judge("cake", FoodClassifier.SWEET, 1, dia).level);
        HashSet<String> bp = new HashSet<>(Arrays.asList("bp"));
        assertEquals(-1, FoodClassifier.judge("achar", FoodClassifier.SALTY, 1, bp).level);
    }

    @Test public void everyCategoryProducesAVerdict() {
        for (String c : FoodClassifier.PICKABLE) {
            FoodClassifier.Verdict v = FoodClassifier.judge("x", c, 1, null);
            assertNotNull(v.label);
            assertFalse(v.why.isEmpty());
            assertNotNull(FoodClassifier.categoryLabel(c));
        }
        assertNotNull(FoodClassifier.daySummary(Collections.emptyList()));
    }
}
