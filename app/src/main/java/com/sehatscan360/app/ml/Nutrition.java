package com.sehatscan360.app.ml;

/** Daily energy and protein estimate (Mifflin-St Jeor). A starting point only, not a prescription. Pure Java. */
public final class Nutrition {
    public static final class Result {
        public final int bmr, kcal, proteinG, carbsG, fatG;
        public final double waterL;

        Result(int bmr, int kcal, int proteinG, int carbsG, int fatG, double waterL) {
            this.bmr = bmr;
            this.kcal = kcal;
            this.proteinG = proteinG;
            this.carbsG = carbsG;
            this.fatG = fatG;
            this.waterL = waterL;
        }
    }

    private Nutrition() {}

    public static boolean valid(int age, double cm, double kg) { return age >= 15 && age <= 90 && cm >= 120 && cm <= 230 && kg >= 30 && kg <= 250; }

    /**
     * @param activity 0 mostly sitting, 1 light (1-3 days a week), 2 moderate (3-5 days), 3 very active
     * @param goal -1 lose weight slowly, 0 stay the same, 1 gain slowly
     */
    public static Result compute(boolean male, int age, double cm, double kg, int activity, int goal) {
        double bmr = 10 * kg + 6.25 * cm - 5 * age + (male ? 5 : -161);
        double[] factor = {1.2, 1.375, 1.55, 1.725};
        double tdee = bmr * factor[Math.max(0, Math.min(3, activity))];
        double target = tdee + (goal < 0 ? -400 : goal > 0 ? 300 : 0);
        double floor = male ? 1500 : 1200; // never suggest less than this
        if (target < floor) target = floor;
        double protPerKg = goal < 0 ? 1.2 : activity >= 2 ? 1.2 : 0.9;
        int protein = (int) Math.round(kg * protPerKg);
        int fat = (int) Math.round(target * 0.28 / 9);
        int carbs = (int) Math.round((target - protein * 4 - fat * 9) / 4);
        double water = Math.round(kg * 0.033 * 10) / 10.0;
        return new Result((int) Math.round(bmr), (int) Math.round(target), protein, Math.max(0, carbs), fat, water);
    }
}
