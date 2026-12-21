package com.sehatscan360.app.ml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Judges a food the user typed in their own words (English or Roman Urdu): "Should I have eaten this?"
 * Offline keyword matching, no network. General awareness only. Pure Java, no Android classes.
 */
public final class FoodClassifier {
    private FoodClassifier() {}

    public static final String FRIED = "fried", SWEET = "sweet", FIZZY = "fizzy", PROCESSED = "processed",
            SALTY = "salty", HEAVY = "heavy", REFINED = "refined", GOOD = "good", FRUITVEG = "fruitveg",
            PROTEIN = "protein", DAIRY = "dairy", DRINK = "drink";

    /** Order matters for display in the "pick a type" dialog. */
    public static final String[] PICKABLE = {FRIED, SWEET, FIZZY, PROCESSED, SALTY, HEAVY, REFINED, GOOD, FRUITVEG, PROTEIN};

    private static final Map<String, String[]> WORDS = new LinkedHashMap<>();
    static {
        WORDS.put(FIZZY, new String[]{"cola", "coke", "pepsi", "sprite", "fanta", "7up", "7 up", "mirinda", "mountain dew", "dew",
                "energy drink", "red bull", "sting", "soda", "fizzy", "cold drink", "soft drink", "slice", "rooh afza sharbat", "packed juice", "tetra pack"});
        WORDS.put(FRIED, new String[]{"samosa", "pakora", "pakoray", "pakore", "fries", "french fries", "nuggets", "fried", "fry ", "chicken broast",
                "broast", "zinger", "spring roll", "kachori", "puri", "poori", "bhatura", "bhature", "fish fry", "tempura", "onion ring", "paratha roll",
                "chips", "kurkure", "lays", "potato chips", "chana chaat fried", "dahi bhalla", "jalebi", "fritters", "tikki", "kebab fried", "shami kebab"});
        WORDS.put(SWEET, new String[]{"cake", "pastry", "mithai", "gulab jamun", "rasgulla", "ras malai", "barfi", "laddu", "ladoo", "ice cream", "icecream",
                "kulfi", "chocolate", "candy", "toffee", "toffy", "halwa", "gajar halwa", "kheer", "custard", "brownie", "donut", "doughnut", "cookie",
                "biscuit", "biscuits", "cream roll", "sweet", "meetha", "sugar", "cheeni", "gur", "shake", "milkshake", "falooda", "rabri", "pudding",
                "cupcake", "cheesecake", "nutella", "jam", "syrup", "sharbat", "sherbet", "tea with sugar", "mithi lassi", "sweet lassi", "lollipop", "chewing gum"});
        WORDS.put(PROCESSED, new String[]{"burger", "pizza", "shawarma", "hot dog", "sausage", "salami", "instant noodles", "noodles", "maggi", "cup noodles",
                "ramen", "nuggets", "frozen", "canned", "ketchup", "mayo", "mayonnaise", "mayonaise", "fast food", "deep dish", "sandwich with mayo",
                "club sandwich", "pasta cream", "alfredo", "popcorn caramel", "cheese slice", "processed cheese", "cheese burger", "wrap", "subway", "kfc", "mcdonald", "dominos", "chicken tikka pizza"});
        WORDS.put(SALTY, new String[]{"pickle", "achar", "achaar", "namkeen", "papad", "salted", "salty", "nimko", "extra salt", "bhujia", "dry fruit salted",
                "salted peanuts", "olives", "soy sauce", "chutney bottle", "chaat masala", "dahi baray", "bar b q"});
        WORDS.put(HEAVY, new String[]{"nihari", "paya", "haleem", "biryani", "pulao", "karahi", "korma", "butter chicken", "mutton", "gosht", "keema",
                "tikka", "bbq", "barbecue", "seekh", "ghee", "desi ghee", "malai", "makhni", "makhani", "cream", "oily", "tarka heavy", "halwa puri",
                "siri paye", "chargha", "steam roast", "chicken karahi", "mutton karahi", "paratha", "parathay", "aloo paratha", "stuffed paratha", "channay puri"});
        WORDS.put(REFINED, new String[]{"white bread", "bread", "maida", "naan", "naan khatai", "rusk", "cornflakes", "white rice", "chawal", "rice",
                "plain rice", "sheermal", "roghni naan", "kulcha", "bun", "bakery", "pav", "toast"});
        WORDS.put(FRUITVEG, new String[]{"apple", "seb", "banana", "kela", "orange", "malta", "kinnow", "mango", "aam", "guava", "amrood", "papaya", "papita",
                "pomegranate", "anar", "grapes", "angoor", "melon", "kharbooza", "tarbooz", "watermelon", "peach", "aloo bukhara", "plum", "pear", "nashpati",
                "strawberry", "berries", "dates", "khajoor", "fig", "anjeer", "salad", "sabzi", "sabzi", "vegetable", "spinach", "palak", "saag", "carrot", "gajar",
                "cucumber", "kheera", "tomato", "tamatar", "okra", "bhindi", "lauki", "tori", "karela", "gobhi", "cauliflower", "broccoli", "peas", "matar",
                "beans", "fruit", "phal", "fruit chaat", "turnip", "shaljam", "mooli", "cabbage", "capsicum", "shimla mirch", "pumpkin", "kaddu", "tinda", "baingan"});
        WORDS.put(PROTEIN, new String[]{"egg", "anda", "boiled egg", "omelette", "omelet", "daal", "dal", "lentil", "lentils", "chana", "chickpea", "chickpeas",
                "rajma", "lobia", "moong", "masoor", "grilled chicken", "boiled chicken", "chicken breast", "fish", "machli", "tofu", "yakhni", "grilled fish",
                "chicken soup", "sprouts", "mash"});
        WORDS.put(GOOD, new String[]{"roti", "chapati", "phulka", "brown bread", "daliya", "oats", "oatmeal", "khichdi", "jau", "barley", "talbina", "brown rice",
                "multigrain", "whole wheat", "atta roti", "bajra", "jowar", "makai", "corn roti", "walnut", "akhrot", "almond", "badam", "nuts", "mixed nuts",
                "olive oil", "flax", "chia", "sabja", "soup", "moong soup", "vegetable soup", "ghar ka khana", "homemade", "boiled", "steamed", "grilled"});
        WORDS.put(DAIRY, new String[]{"milk", "doodh", "dahi", "yogurt", "yoghurt", "lassi", "raita", "paneer", "cheese", "butter", "chaach", "chaas", "lassi plain"});
        WORDS.put(DRINK, new String[]{"water", "paani", "pani", "green tea", "tea", "chai", "coffee", "lemon water", "nimbu pani", "jeera water", "saunf water",
                "coconut water", "daab", "ors", "juice", "fresh juice", "sugarcane", "ganna", "rooh afza"});
    }

    /** What the verdict says. {@code level}: 2 great, 1 fine, 0 limit, -1 avoid today. */
    public static final class Verdict {
        public final String name, category, label, headline;
        public final int level;
        public final List<String> why = new ArrayList<>();
        public final List<String> instead = new ArrayList<>();
        public final List<String> afterwards = new ArrayList<>();

        Verdict(String name, String category, int level, String label, String headline) {
            this.name = name;
            this.category = category;
            this.level = level;
            this.label = label;
            this.headline = headline;
        }
    }

    /** Best matching category for typed text, or null when nothing is known. Unhealthy categories win over healthy ones. */
    public static String categoryOf(String text) {
        String t = " " + normalize(text) + " ";
        String[] order = {FIZZY, FRIED, SWEET, PROCESSED, SALTY, HEAVY, REFINED, GOOD, PROTEIN, FRUITVEG, DAIRY, DRINK};
        for (String cat : order) {
            for (String w : WORDS.get(cat)) {
                String x = w.trim().toLowerCase(Locale.ROOT);
                if (x.length() < 3) continue;
                if (t.contains(" " + x + " ") || t.contains(" " + x + "s ") || (x.length() >= 5 && t.contains(x))) return cat;
            }
        }
        return null;
    }

    public static String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
    }

    /** Portion: 0 small, 1 normal, 2 large. */
    public static Verdict judge(String name, String category, int portion, Set<String> conditions) {
        String cat = category == null ? GOOD : category;
        boolean dia = conditions != null && conditions.contains("diabetes");
        boolean bp = conditions != null && conditions.contains("bp");
        boolean chol = conditions != null && conditions.contains("cholesterol");
        boolean acid = conditions != null && conditions.contains("acidity");
        boolean wt = conditions != null && conditions.contains("weight");
        boolean anem = conditions != null && conditions.contains("anemia");
        int level;
        Verdict v;
        switch (cat) {
            case FIZZY:
                level = portion == 0 && !dia ? 0 : -1;
                v = new Verdict(name, cat, level, level < 0 ? "Better not" : "Limit", "Sugary fizzy drinks are best avoided");
                v.why.add("One can has about 7 to 10 teaspoons of sugar and no nutrition. Your body takes it in very fast and sugar spikes.");
                v.why.add("Regular intake is linked with weight gain, fatty liver, tooth decay and type 2 diabetes.");
                if (dia) v.why.add("With diabetes this can push your blood sugar up quickly.");
                if (acid) v.why.add("Fizz and caffeine can worsen acidity and heartburn.");
                v.instead.add("Plain water, lemon and mint water, or salted lassi.");
                v.instead.add("If you crave fizz: soda water with lemon and no sugar.");
                v.afterwards.add("Drink 2 glasses of water and take a 15 minute walk. Skip other sweets today.");
                break;
            case FRIED:
                level = portion == 0 && !chol ? 0 : -1;
                v = new Verdict(name, cat, level, level < 0 ? "Better not" : "Limit", "Deep-fried food is heavy on the heart and stomach");
                v.why.add("Frying soaks food in oil, which adds many calories and unhealthy fats.");
                v.why.add("Reused oil carries harmful compounds. Eaten often, it raises cholesterol and weight.");
                if (chol) v.why.add("With high cholesterol, fried food directly works against you.");
                if (acid) v.why.add("Fried food stays long in the stomach and triggers acid and heartburn.");
                if (wt) v.why.add("It adds many calories that do not fill you for long.");
                v.instead.add("Baked, air-fried or tawa-cooked versions. Roasted chana or a handful of nuts for a crunchy snack.");
                v.afterwards.add("Make your next meal light: salad, daal or vegetables. Walk for 20 minutes.");
                break;
            case SWEET:
                level = dia ? -1 : portion == 2 ? -1 : 0;
                v = new Verdict(name, cat, level, level < 0 ? "Better not" : "Limit", "Sweets are fine only now and then, in a small portion");
                v.why.add("It is mostly sugar and refined flour. It gives quick energy, then a crash and more hunger.");
                if (dia) v.why.add("With diabetes this can raise blood sugar a lot. Please check your sugar level and follow your doctor's plan.");
                if (wt) v.why.add("Sweets add many calories and are easy to overeat.");
                v.why.add("Frequent sugar harms teeth and raises the risk of diabetes.");
                v.instead.add("A fruit, 2 dates, a small piece of dark chocolate, or kheer made with less sugar.");
                v.afterwards.add("Brush or rinse your mouth, walk for 15 minutes after, and have your next meal rich in protein and vegetables.");
                break;
            case PROCESSED:
                level = portion == 0 ? 0 : -1;
                v = new Verdict(name, cat, level, level < 0 ? "Better not" : "Limit", "Fast and packaged food is high in salt, fat and additives");
                v.why.add("Usually high in salt, unhealthy fats and refined flour, with few vegetables and little fibre.");
                if (bp) v.why.add("The hidden salt can raise your blood pressure.");
                if (chol) v.why.add("Processed meat and cheese raise bad cholesterol.");
                if (acid) v.why.add("Spicy sauces and greasy food often trigger acidity.");
                v.instead.add("Home-made version: chicken burger with a whole wheat bun and salad, or home-made pizza on a roti.");
                v.afterwards.add("Drink plenty of water, skip salty snacks later today, and add a vegetable or salad to your next meal.");
                break;
            case SALTY:
                level = bp ? -1 : 0;
                v = new Verdict(name, cat, level, level < 0 ? "Better not" : "Limit", "Very salty food, keep it small");
                v.why.add("Too much salt raises blood pressure and strains kidneys. Adults should keep salt under about 1 teaspoon (5 g) a day, all food included.");
                if (bp) v.why.add("With high blood pressure, salty pickles and snacks are best avoided.");
                v.instead.add("Fresh salad with lemon, roasted unsalted chana, or cucumber with a pinch of black salt.");
                v.afterwards.add("Drink water and use no extra salt in your next meals.");
                break;
            case HEAVY:
                level = portion == 2 || chol || wt ? -1 : 0;
                v = new Verdict(name, cat, level, level < 0 ? "Better not" : "Limit", "Rich, oily dish: enjoy a small portion");
                v.why.add("Rich desi dishes are usually made with a lot of oil or ghee and are high in calories and fat.");
                if (chol) v.why.add("The saturated fat is hard on your cholesterol.");
                if (acid) v.why.add("Oily, spicy food commonly causes acidity and heartburn.");
                if (dia && (name.toLowerCase(Locale.ROOT).contains("biryani") || name.toLowerCase(Locale.ROOT).contains("pulao")))
                    v.why.add("Rice dishes raise blood sugar quickly. Take a small portion with a big salad.");
                v.instead.add("Half the portion, with a large salad or raita. Skim the oil off the top. Choose grilled or boiled meat.");
                v.afterwards.add("Do not lie down for 2 to 3 hours. Take a gentle walk and keep dinner light.");
                break;
            case REFINED:
                level = dia || wt ? 0 : 1;
                v = new Verdict(name, cat, level, level == 0 ? "Limit" : "Okay in moderation", "Refined carbohydrate: keep portions sensible");
                v.why.add("White flour and polished rice have little fibre and raise blood sugar faster than whole grains.");
                if (dia) v.why.add("With diabetes, keep to a small portion and pair it with vegetables and protein.");
                v.instead.add("Whole wheat roti, brown bread, daliya or brown rice.");
                v.afterwards.add("Add a salad or daal to the meal to slow sugar absorption.");
                break;
            case PROTEIN:
                level = 2;
                v = new Verdict(name, cat, level, "Good choice", "Good protein, it keeps you full");
                v.why.add("Protein builds muscle, keeps you full longer and steadies blood sugar.");
                if (anem) v.why.add("Daal, eggs and meat also give iron. Add lemon or orange for better absorption, and avoid tea right after.");
                if (chol && name.toLowerCase(Locale.ROOT).contains("egg")) v.why.add("With high cholesterol, ask your doctor how many eggs per week are right for you.");
                v.instead.add("Cook it with little oil, boiled, grilled or in a light curry.");
                break;
            case FRUITVEG:
                level = 2;
                v = new Verdict(name, cat, level, "Great choice", "Fruit and vegetables are what your body loves");
                v.why.add("They give fibre, vitamins, minerals and water for very few calories.");
                if (dia) v.why.add("With diabetes, take fruit in a small portion and whole instead of juiced, and avoid very sweet fruit in large amounts.");
                if (anem) v.why.add("Green leafy vegetables help with iron. Take them with lemon.");
                v.instead.add("Aim for 5 portions of fruit and vegetables a day. Eat the colours: green, orange, red.");
                break;
            case DAIRY:
                level = 1;
                v = new Verdict(name, cat, level, "Good", "Dairy gives calcium and protein");
                v.why.add("Plain dahi and milk give calcium, protein and good bacteria for the gut.");
                if (chol || wt) v.why.add("Choose low-fat versions and avoid adding sugar.");
                if (dia) v.why.add("Choose plain, unsweetened dahi or lassi.");
                v.instead.add("Plain dahi, plain milk or salted lassi instead of sweet lassi or flavoured milk.");
                break;
            case DRINK:
                boolean sugary = name.toLowerCase(Locale.ROOT).contains("juice") || name.toLowerCase(Locale.ROOT).contains("sugarcane")
                        || name.toLowerCase(Locale.ROOT).contains("ganna") || name.toLowerCase(Locale.ROOT).contains("rooh");
                level = sugary ? 0 : 1;
                v = new Verdict(name, cat, level, sugary ? "Limit" : "Good", sugary ? "Sweet drinks add a lot of sugar" : "A healthy drink");
                if (sugary) {
                    v.why.add("Juice and cane juice have lots of sugar without the fibre of the whole fruit.");
                    v.instead.add("The whole fruit, or a small glass diluted with water.");
                } else {
                    v.why.add("Water, green tea and plain drinks keep you hydrated. Keep tea and coffee to 2 or 3 cups, with little sugar and not late at night.");
                }
                break;
            default: // GOOD
                level = 2;
                v = new Verdict(name, GOOD, level, "Good choice", "Wholesome, home-style food");
                v.why.add("Whole grains, nuts, soups and home cooking give fibre and slow energy.");
                if (dia) v.why.add("Good for steady blood sugar. Keep portions sensible.");
                v.instead.add("Keep it balanced: half the plate vegetables, a quarter protein, a quarter whole grain.");
        }
        if (v.level >= 0 && portion == 2 && (cat.equals(SWEET) || cat.equals(FRIED) || cat.equals(HEAVY))) v.why.add("A large portion makes this worse. Next time try half.");
        if (v.level >= 1 && portion == 2) v.why.add("Even healthy food adds calories when portions are large.");
        return v;
    }

    /** One-line summary of a whole day's custom entries. */
    public static String daySummary(List<Verdict> items) {
        if (items.isEmpty()) return "Nothing added yet.";
        int bad = 0, good = 0;
        for (Verdict v : items) { if (v.level < 0) bad++; else if (v.level >= 2) good++; }
        if (bad == 0 && good > 0) return "A great day so far: " + good + " healthy choice(s) and nothing you should have skipped.";
        if (bad == 0) return "No big problems today. Keep portions sensible.";
        if (bad >= 3) return bad + " items today were better skipped. One day is not a disaster, but if most days look like this, weight gain, high blood sugar, cholesterol and acidity become likely. Make tomorrow lighter.";
        return bad + " item(s) today were better skipped. Balance them with vegetables, water and a walk.";
    }

    public static String categoryLabel(String c) {
        switch (c) {
            case FRIED: return "Fried food or snack";
            case SWEET: return "Sweet or dessert";
            case FIZZY: return "Fizzy or sugary drink";
            case PROCESSED: return "Fast food or packaged";
            case SALTY: return "Very salty";
            case HEAVY: return "Rich and oily dish";
            case REFINED: return "White flour or white rice";
            case GOOD: return "Wholesome home food";
            case FRUITVEG: return "Fruit or vegetable";
            case PROTEIN: return "Protein food";
            case DAIRY: return "Dairy";
            default: return "Drink";
        }
    }
}
