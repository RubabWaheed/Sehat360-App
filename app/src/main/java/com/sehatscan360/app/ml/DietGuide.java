package com.sehatscan360.app.ml;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Food guide for allergies, common conditions and halal eating, plus an ingredient-label checker.
 * General awareness only: it does not replace a doctor or dietitian, and an allergy can be life-threatening,
 * so the person must always read the real label. Pure Java (unit tested).
 */
public final class DietGuide {
    public static final String[] ALLERGENS = {"milk", "egg", "gluten", "peanut", "treenut", "soy", "fish", "shellfish", "sesame"};
    public static final String[] CONDITIONS = {"diabetes", "bp", "cholesterol", "anemia", "acidity", "weight"};

    private static final Map<String, String> LABEL = new LinkedHashMap<>();
    static {
        LABEL.put("milk", "Milk / dairy (doodh)");
        LABEL.put("egg", "Egg (anda)");
        LABEL.put("gluten", "Wheat / gluten (gandum)");
        LABEL.put("peanut", "Peanut (mungphali)");
        LABEL.put("treenut", "Tree nuts (badam, akhrot, pista, kaju)");
        LABEL.put("soy", "Soy");
        LABEL.put("fish", "Fish (machli)");
        LABEL.put("shellfish", "Shellfish / prawns (jhinga)");
        LABEL.put("sesame", "Sesame (til)");
        LABEL.put("diabetes", "Diabetes / high sugar");
        LABEL.put("bp", "High blood pressure");
        LABEL.put("cholesterol", "High cholesterol");
        LABEL.put("anemia", "Anaemia (low iron)");
        LABEL.put("acidity", "Acidity / gastritis");
        LABEL.put("weight", "Weight loss");
    }

    public static String label(String id) { return LABEL.containsKey(id) ? LABEL.get(id) : id; }

    /** Hidden places an allergen hides in packaged and home food (shown to the person). */
    public static String hiddenSources(String a) {
        switch (a) {
            case "milk": return "butter, ghee, cream, whey, casein, lactose, milk powder, khoya, paneer, many biscuits, bread, chocolate, mithai and gravies thickened with cream or dahi.";
            case "egg": return "mayonnaise, cakes, biscuits, pasta, batter and coating, glazed bread, ice cream, some sauces and shami kebab or koftay binding.";
            case "gluten": return "roti, naan, bread, maida, suji, seviyan, barley or malt (malt vinegar, malt drinks), soy sauce, soups and masala mixes thickened with flour, oats (cross-contact), fried food coated in flour.";
            case "peanut": return "peanut oil, satay or chinese sauces, chocolate and bars, namkeen and mixture, some curries and desserts, gajak and chikki. Tiny traces can be enough.";
            case "treenut": return "mithai, kheer, halwa, baklava, pesto, ice cream, chocolate spreads, marzipan, korma and biryani garnish, cakes and cookies.";
            case "soy": return "soya sauce, soy lecithin (E322) in chocolate and bread, vegetable oil blends, nuggets and sausages, soy protein, tofu, some masala mixes.";
            case "fish": return "fish sauce, worcestershire sauce, some caesar dressings, fish gelatine, omega-3 products and fried food cooked in the same oil.";
            case "shellfish": return "prawn crackers, seafood stock, some chinese sauces and fried rice, fish cakes, shared fryer oil.";
            case "sesame": return "tahini, hummus, halva, til laddu, gajak, bread and bun toppings, bakery items, some namkeen and spice mixes.";
            default: return "";
        }
    }

    // ------------------------------------------------------------------ foods

    public static final class Food {
        public final String id, en, ru, role, slots;
        public final Set<String> allergens, avoidFor, goodFor;

        Food(String id, String en, String ru, String role, String slots, String allergens, String avoidFor, String goodFor) {
            this.id = id;
            this.en = en;
            this.ru = ru;
            this.role = role;
            this.slots = slots;
            this.allergens = set(allergens);
            this.avoidFor = set(avoidFor);
            this.goodFor = set(goodFor);
        }

        public String name() { return ru.isEmpty() ? en : en + " (" + ru + ")"; }
    }

    private static Set<String> set(String csv) {
        Set<String> s = new HashSet<>();
        if (csv != null && !csv.isEmpty()) s.addAll(Arrays.asList(csv.split(",")));
        return s;
    }

    private static final List<Food> FOODS = new ArrayList<>();
    private static void f(String id, String en, String ru, String role, String slots, String allergens, String avoidFor, String goodFor) {
        FOODS.add(new Food(id, en, ru, role, slots, allergens, avoidFor, goodFor));
    }

    static {
        // role: carb protein dairy veg fruit nut snack treat drink fat    slots: B L D S
        f("roti", "Whole wheat roti", "gandum ki roti", "carb", "BLD", "gluten", "", "");
        f("rice", "White rice", "chawal", "carb", "LD", "", "diabetes,weight", "");
        f("brownrice", "Brown rice", "", "carb", "LD", "", "", "diabetes,weight,cholesterol");
        f("oats", "Oats", "", "carb", "B", "gluten", "", "diabetes,cholesterol,weight");
        f("daliya", "Daliya (broken wheat)", "", "carb", "B", "gluten", "", "diabetes,cholesterol,weight,bp");
        f("makki", "Makki ki roti (corn)", "", "carb", "LD", "", "", "");
        f("bajra", "Bajra or jowar roti", "", "carb", "LD", "", "", "diabetes,weight,anemia");
        f("paratha", "Paratha", "", "carb", "B", "gluten", "cholesterol,weight,acidity,diabetes", "");
        f("naan", "Naan", "", "carb", "LD", "gluten,milk", "weight,diabetes", "");
        f("bread", "White bread", "", "carb", "B", "gluten", "diabetes,weight", "");
        f("chickengrill", "Grilled or boiled chicken (halal)", "", "protein", "LD", "", "", "weight,diabetes,cholesterol");
        f("chickencurry", "Chicken salan (halal)", "", "protein", "LD", "", "acidity", "");
        f("eggboiled", "Boiled egg", "anda", "protein", "BS", "egg", "cholesterol", "anemia,weight");
        f("omelette", "Omelette", "", "protein", "B", "egg", "cholesterol,acidity", "");
        f("daal", "Daal (lentils)", "", "protein", "LD", "", "", "diabetes,cholesterol,anemia,weight,bp");
        f("chana", "Chana (chickpeas)", "", "protein", "LDS", "", "acidity", "diabetes,cholesterol,anemia,weight");
        f("rajma", "Rajma (kidney beans)", "", "protein", "LD", "", "acidity", "diabetes,cholesterol,anemia");
        f("fishgrill", "Grilled fish", "machli", "protein", "LD", "fish", "", "cholesterol,bp");
        f("fishfry", "Fried fish", "", "protein", "LD", "fish", "cholesterol,weight,acidity", "");
        f("prawn", "Prawns", "jhinga", "protein", "LD", "shellfish", "cholesterol", "");
        f("mutton", "Mutton (halal)", "", "protein", "LD", "", "cholesterol,weight,acidity,bp", "anemia");
        f("beef", "Beef (halal)", "", "protein", "LD", "", "cholesterol,weight", "anemia");
        f("kaleji", "Liver (kaleji, halal)", "", "protein", "L", "", "cholesterol", "anemia");
        f("tofu", "Tofu", "", "protein", "LD", "soy", "", "cholesterol,weight");
        f("paneer", "Paneer", "", "protein", "LD", "milk", "cholesterol,weight", "");
        f("milk", "Milk", "doodh", "dairy", "BS", "milk", "", "");
        f("dahi", "Plain dahi (yogurt)", "", "dairy", "BLDS", "milk", "", "weight,diabetes,acidity");
        f("lassisalt", "Salted lassi", "", "drink", "LS", "milk", "bp", "");
        f("lassisweet", "Sweet lassi", "", "drink", "LS", "milk", "diabetes,weight", "");
        f("cheese", "Cheese", "", "dairy", "BS", "milk", "cholesterol,bp,weight", "");
        f("ghee", "Desi ghee", "", "fat", "LD", "milk", "cholesterol,weight", "");
        f("butter", "Butter", "makhan", "fat", "B", "milk", "cholesterol,weight", "");
        f("palak", "Palak (spinach)", "", "veg", "LD", "", "", "anemia,diabetes,bp,weight,cholesterol");
        f("karela", "Karela", "", "veg", "LD", "", "", "diabetes,weight");
        f("lauki", "Lauki or tori", "", "veg", "LD", "", "", "acidity,weight,bp,diabetes");
        f("bhindi", "Bhindi (okra)", "", "veg", "LD", "", "", "diabetes,weight");
        f("aloo", "Aloo (potato)", "", "veg", "LD", "", "diabetes,weight", "");
        f("gobi", "Gobi (cauliflower)", "", "veg", "LD", "", "acidity", "weight");
        f("mixsabzi", "Mixed vegetable sabzi", "", "veg", "LD", "", "", "diabetes,weight,bp,cholesterol");
        f("salad", "Kachumber salad", "", "veg", "LDS", "", "", "weight,diabetes,cholesterol,bp");
        f("apple", "Apple", "seb", "fruit", "BS", "", "", "cholesterol,weight,diabetes");
        f("banana", "Banana", "kela", "fruit", "BS", "", "diabetes,weight,acidity", "bp");
        f("orange", "Orange or malta", "", "fruit", "BS", "", "acidity", "anemia");
        f("guava", "Guava", "amrood", "fruit", "BS", "", "acidity", "diabetes,weight");
        f("mango", "Mango", "aam", "fruit", "BS", "", "diabetes,weight", "");
        f("dates", "Dates", "khajoor", "fruit", "BS", "", "diabetes,weight", "anemia");
        f("papaya", "Papaya", "papita", "fruit", "BS", "", "", "acidity,weight");
        f("pomegranate", "Pomegranate", "anaar", "fruit", "BS", "", "", "anemia,bp,cholesterol");
        f("watermelon", "Watermelon", "tarbooz", "fruit", "S", "", "diabetes", "bp,weight");
        f("almonds", "Almonds", "badam", "nut", "BS", "treenut", "", "cholesterol,diabetes");
        f("walnuts", "Walnuts", "akhrot", "nut", "BS", "treenut", "", "cholesterol,bp");
        f("peanuts", "Peanuts", "mungphali", "nut", "S", "peanut", "weight", "");
        f("tilladoo", "Til (sesame) laddu", "", "treat", "S", "sesame", "diabetes,weight", "");
        f("chia", "Chia or flax seeds", "", "nut", "B", "", "", "diabetes,cholesterol,weight");
        f("samosa", "Samosa", "", "snack", "S", "gluten", "cholesterol,weight,acidity,diabetes", "");
        f("pakora", "Pakora", "", "snack", "S", "", "cholesterol,weight,acidity,diabetes", "");
        f("chips", "Chips or namkeen", "", "snack", "S", "", "bp,weight,acidity", "");
        f("biscuit", "Biscuits", "", "snack", "S", "gluten,milk,egg", "diabetes,weight", "");
        f("roastedchana", "Roasted chana", "bhuna chana", "snack", "S", "", "", "diabetes,weight,cholesterol,anemia");
        f("popcorn", "Plain popcorn", "", "snack", "S", "", "", "weight");
        f("chocolate", "Milk chocolate", "", "treat", "S", "milk", "diabetes,weight", "");
        f("icecream", "Ice cream", "", "treat", "S", "milk,egg", "diabetes,weight,cholesterol", "");
        f("gulabjamun", "Gulab jamun or mithai", "", "treat", "S", "milk,gluten", "diabetes,weight,cholesterol", "");
        f("kheer", "Kheer", "", "treat", "S", "milk", "diabetes,weight", "");
        f("water", "Water", "paani", "drink", "BLDS", "", "", "diabetes,bp,weight,cholesterol,anemia,acidity");
        f("greentea", "Green tea (no sugar)", "", "drink", "BS", "", "", "diabetes,weight,cholesterol");
        f("chaisugar", "Chai with sugar", "", "drink", "BS", "milk", "diabetes,weight,acidity", "");
        f("chaiplain", "Chai without sugar", "", "drink", "BS", "milk", "", "");
        f("coconut", "Coconut water", "", "drink", "S", "", "", "bp");
        f("lemonwater", "Lemon water (no sugar)", "nimbu pani", "drink", "LS", "", "acidity", "weight,bp");
        f("juicepack", "Packaged juice", "", "drink", "S", "", "diabetes,weight", "");
        f("softdrink", "Soft drinks", "", "drink", "S", "", "diabetes,weight,bp,acidity", "");
        // sunnah foods and sick-day foods
        f("honey", "Honey", "shahad", "treat", "BS", "", "diabetes,weight", "");
        f("kalonji", "Black seed (kalonji)", "", "nut", "BLD", "", "", "cholesterol,diabetes");
        f("oliveoil", "Olive oil (zaitoon)", "", "fat", "LD", "", "", "cholesterol,bp");
        f("jau", "Barley (jau) roti or soup", "", "carb", "LD", "gluten", "", "diabetes,cholesterol,weight");
        f("talbina", "Talbina (barley porridge)", "", "carb", "B", "gluten,milk", "", "cholesterol,bp");
        f("anjeer", "Figs (anjeer)", "", "fruit", "BS", "", "diabetes,weight", "");
        f("kharbooza", "Melon (kharbooza)", "", "fruit", "S", "", "diabetes", "bp");
        f("kheera", "Cucumber (kheera)", "", "veg", "LDS", "", "", "weight,bp,diabetes");
        f("khichdi", "Moong daal khichdi", "", "carb", "LD", "", "", "acidity,weight,bp");
        f("yakhni", "Chicken yakhni (clear soup)", "", "protein", "LD", "", "", "weight,bp,acidity");
        f("moongsoup", "Moong daal soup", "", "protein", "LD", "", "", "diabetes,weight,bp,cholesterol,acidity");
        f("soup", "Clear vegetable soup", "", "veg", "D", "", "", "weight,bp");
    }

    public static List<Food> foods() { return Collections.unmodifiableList(FOODS); }

    /** Result for one food: avoid (with reasons) or safe (and maybe a good choice). */
    public static final class Verdict {
        public final Food food;
        public final boolean avoid, good;
        public final List<String> reasons; // allergen / condition ids

        Verdict(Food food, boolean avoid, boolean good, List<String> reasons) {
            this.food = food;
            this.avoid = avoid;
            this.good = good;
            this.reasons = reasons;
        }
    }

    public static List<Verdict> evaluate(Set<String> allergies, Set<String> conditions) {
        List<Verdict> out = new ArrayList<>();
        for (Food fd : FOODS) {
            List<String> why = new ArrayList<>();
            for (String a : fd.allergens) if (allergies.contains(a)) why.add(a);
            boolean allergic = !why.isEmpty();
            for (String c : fd.avoidFor) if (conditions.contains(c)) why.add(c);
            boolean good = false;
            for (String c : fd.goodFor) if (conditions.contains(c)) good = true;
            out.add(new Verdict(fd, !why.isEmpty(), good && why.isEmpty(), why));
            if (allergic) continue;
        }
        return out;
    }

    /** One-day plan: breakfast, lunch, snack, dinner. Only foods that are safe for this person are used. */
    public static List<List<Food>> plan(Set<String> allergies, Set<String> conditions, int seed) {
        List<Verdict> all = evaluate(allergies, conditions);
        List<List<Food>> meals = new ArrayList<>();
        String[] slotLetters = {"B", "L", "S", "D"};
        String[][] roles = {{"carb", "protein", "drink"}, {"carb", "protein", "veg"}, {"fruit", "nut", "snack"}, {"carb", "protein", "veg"}};
        for (int m = 0; m < 4; m++) {
            List<Food> meal = new ArrayList<>();
            for (int r = 0; r < roles[m].length; r++) {
                List<Food> good = new ArrayList<>(), ok = new ArrayList<>();
                for (Verdict v : all) {
                    if (v.avoid || !v.food.role.equals(roles[m][r]) || v.food.slots.indexOf(slotLetters[m]) < 0) continue;
                    if (m == 2 && r == 2 && (v.food.id.equals("chips") || v.food.id.equals("biscuit"))) continue;
                    (v.good ? good : ok).add(v.food);
                }
                List<Food> pool = !good.isEmpty() ? good : ok;
                if (m == 2 && r > 0 && !meal.isEmpty()) continue; // snack: just one item
                if (!pool.isEmpty()) meal.add(pool.get(Math.floorMod(seed + m * 3 + r, pool.size())));
            }
            meals.add(meal);
        }
        return meals;
    }

    // ------------------------------------------------------------------ ingredient checker

    private static final Map<String, String[]> ALLERGEN_WORDS = new LinkedHashMap<>();
    static {
        ALLERGEN_WORDS.put("milk", new String[]{"milk", "whey", "casein", "caseinate", "lactose", "butter", "ghee", "cream", "cheese", "yogurt", "yoghurt", "dahi", "paneer", "khoya", "dairy", "milk solids", "milk powder", "lassi", "doodh"});
        ALLERGEN_WORDS.put("egg", new String[]{"egg", "albumin", "albumen", "mayonnaise", "ovalbumin", "lysozyme", "meringue", "anda"});
        ALLERGEN_WORDS.put("gluten", new String[]{"wheat", "gluten", "flour", "atta", "maida", "semolina", "suji", "barley", "rye", "malt", "spelt", "seitan", "bread crumbs", "oats"});
        ALLERGEN_WORDS.put("peanut", new String[]{"peanut", "groundnut", "arachis", "mungphali"});
        ALLERGEN_WORDS.put("treenut", new String[]{"almond", "cashew", "walnut", "pistachio", "hazelnut", "pecan", "macadamia", "brazil nut", "tree nut", "marzipan", "praline", "badam", "akhrot", "pista", "kaju"});
        ALLERGEN_WORDS.put("soy", new String[]{"soy", "soya", "soybean", "tofu", "edamame", "miso", "lecithin", "e322"});
        ALLERGEN_WORDS.put("fish", new String[]{"fish", "anchovy", "tuna", "salmon", "cod", "fish sauce", "worcestershire", "machli"});
        ALLERGEN_WORDS.put("shellfish", new String[]{"shrimp", "prawn", "crab", "lobster", "crayfish", "oyster", "mussel", "clam", "squid", "jhinga"});
        ALLERGEN_WORDS.put("sesame", new String[]{"sesame", "tahini", "gingelly", "til"});
    }
    private static final String[] HARAM_WORDS = {"pork", "lard", "bacon", "ham", "pig", "swine", "alcohol", "wine", "beer", "rum", "whisky", "whiskey", "blood plasma", "khinzeer", "suar"};
    private static final String[] DOUBTFUL_WORDS = {"gelatin", "gelatine", "e441", "carmine", "cochineal", "e120", "e542", "e904", "shellac", "e471", "e472", "e473", "e475", "e477", "e481", "e482", "e491", "monoglycerides", "diglycerides", "mono and diglycerides", "e920", "l-cysteine", "cysteine", "rennet", "vanilla extract", "ethanol", "glycerin", "glycerine", "glycerol", "e422", "tallow", "animal fat", "animal shortening", "e631", "e635", "enzymes", "bone phosphate"};

    public static final class CheckResult {
        public final List<String> contains = new ArrayList<>(), traces = new ArrayList<>(), haram = new ArrayList<>(), doubtful = new ArrayList<>();
    }

    private static String clean(String s) {
        return " " + s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim() + " ";
    }

    private static boolean has(String padded, String word) {
        String w = clean(word);
        if (padded.contains(w)) return true;
        String base = w.substring(0, w.length() - 1);
        return padded.contains(base + "s ") || padded.contains(base + "es ");
    }

    /** @param text the ingredient list typed or pasted from a package */
    public static CheckResult check(String text) {
        CheckResult r = new CheckResult();
        String lower = text.toLowerCase(java.util.Locale.ROOT);
        int cut = lower.length();
        for (String m : new String[]{"may contain", "traces of", "contains traces", "produced in a facility", "manufactured in a facility"}) {
            int i = lower.indexOf(m);
            if (i >= 0) cut = Math.min(cut, i);
        }
        String head = clean(lower.substring(0, cut)), tail = clean(lower.substring(cut));
        for (Map.Entry<String, String[]> e : ALLERGEN_WORDS.entrySet()) {
            boolean inHead = false, inTail = false;
            for (String w : e.getValue()) {
                if (has(head, w)) inHead = true;
                if (has(tail, w)) inTail = true;
            }
            if (inHead) r.contains.add(e.getKey());
            else if (inTail) r.traces.add(e.getKey());
        }
        String all = clean(lower);
        for (String w : HARAM_WORDS) if (has(all, w)) r.haram.add(w);
        for (String w : DOUBTFUL_WORDS) if (has(all, w)) r.doubtful.add(w);
        return r;
    }
}
