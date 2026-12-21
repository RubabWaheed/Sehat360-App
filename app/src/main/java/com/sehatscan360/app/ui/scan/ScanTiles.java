package com.sehatscan360.app.ui.scan;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.sehatscan360.app.R;

/** The four scan cards (2 x 2), used on Home and on the Scan Hub. */
public final class ScanTiles {
    private ScanTiles() {}

    /** Scan type of each tile, in the order they are added (also stored as the tile's tag). */
    public static final String[] TYPES = {"heart", "cough", "eyelid", "voice"};

    public static void fill(GridLayout grid, Context c) {
        grid.removeAllViews();
        grid.setColumnCount(2);
        add(grid, c, 0, R.drawable.ic_heart, R.string.heart_rate_scan, R.string.heart_rate_sub,
                new Intent(c, HeartScanActivity.class));
        add(grid, c, 1, R.drawable.ic_cough, R.string.cough_scan, R.string.cough_sub,
                new Intent(c, AudioScanActivity.class).putExtra(AudioScanActivity.EXTRA_MODE, AudioScanActivity.COUGH));
        add(grid, c, 2, R.drawable.ic_eye, R.string.eyelid_scan, R.string.eyelid_sub,
                new Intent(c, EyelidScanActivity.class));
        add(grid, c, 3, R.drawable.ic_mic, R.string.voice_check, R.string.voice_sub,
                new Intent(c, AudioScanActivity.class).putExtra(AudioScanActivity.EXTRA_MODE, AudioScanActivity.VOICE));
    }

    /** Quick tests that need no sensors and no trained model. */
    public static void fillTests(GridLayout grid, Context c) {
        grid.removeAllViews();
        grid.setColumnCount(2);
        addPlain(grid, c, 0, R.drawable.ic_timer, R.string.test_reaction, R.string.test_reaction_sub,
                new Intent(c, com.sehatscan360.app.ui.tests.ReactionActivity.class));
        addPlain(grid, c, 1, R.drawable.ic_cough, R.string.test_breath, R.string.test_breath_sub,
                new Intent(c, com.sehatscan360.app.ui.tests.BreathHoldActivity.class));
        addPlain(grid, c, 2, R.drawable.ic_eye, R.string.test_vision, R.string.test_vision_sub,
                new Intent(c, com.sehatscan360.app.ui.tests.VisionActivity.class));
        addPlain(grid, c, 3, R.drawable.ic_mic, R.string.test_hearing, R.string.test_hearing_sub,
                new Intent(c, com.sehatscan360.app.ui.tests.HearingActivity.class));
        addPlain(grid, c, 4, R.drawable.ic_heart, R.string.vit_title, R.string.vit_tile_sub,
                new Intent(c, com.sehatscan360.app.ui.tests.VitalsActivity.class));
        addPlain(grid, c, 5, R.drawable.ic_notif, R.string.med_title, R.string.med_tile_sub,
                new Intent(c, com.sehatscan360.app.ui.tools.MedicineActivity.class));
    }

    private static final String T = "com.sehatscan360.app.ui.tools.";

    private static Intent act(Context c, String cls) {
        try { return new Intent(c, Class.forName(T + cls)); }
        catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
    }

    private static void fillRows(GridLayout grid, Context c, Object[][] rows) {
        grid.removeAllViews();
        grid.setColumnCount(2);
        for (int i = 0; i < rows.length; i++) {
            addPlain(grid, c, i, (Integer) rows[i][0], (Integer) rows[i][1], (Integer) rows[i][2], (Intent) rows[i][3]);
        }
    }

    public static void fillFood(GridLayout grid, Context c) {
        fillRows(grid, c, new Object[][] {
                {R.drawable.ic_check, R.string.tool_diary, R.string.tool_diary_sub, act(c, "FoodDiaryActivity")},
                {R.drawable.ic_check, R.string.tool_foodcheck, R.string.tool_foodcheck_sub, act(c, "FoodCheckActivity")},
                {R.drawable.ic_timer, R.string.tool_recipes, R.string.tool_recipes_sub, kind(c, "recipes")},
                {R.drawable.ic_check, R.string.tool_detox, R.string.tool_detox_sub, kind(c, "detox")},
                {R.drawable.ic_check, R.string.tool_diet, R.string.tool_diet_sub, act(c, "DietActivity")},
                {R.drawable.ic_warning, R.string.tool_label, R.string.tool_label_sub, act(c, "IngredientActivity")},
                {R.drawable.ic_timer, R.string.tool_calorie, R.string.tool_calorie_sub, act(c, "CalorieActivity")},
                {R.drawable.ic_chat, R.string.tool_vitamins, R.string.tool_vitamins_sub, kind(c, "vitamins")}});
    }

    public static void fillGuides(GridLayout grid, Context c) {
        fillRows(grid, c, new Object[][] {
                {R.drawable.ic_heart, R.string.tool_overthink, R.string.tool_overthink_sub, kind(c, "overthinking")},
                {R.drawable.ic_check, R.string.tool_worry, R.string.tool_worry_sub, act(c, "WorryActivity")},
                {R.drawable.ic_heart, R.string.tool_sunnah, R.string.tool_sunnah_sub, kind(c, "sunnah")},
                {R.drawable.ic_chat, R.string.tool_myths, R.string.tool_myths_sub, kind(c, "myths")},
                {R.drawable.ic_alert, R.string.tool_remedies, R.string.tool_remedies_sub, kind(c, "remedies")},
                {R.drawable.ic_chat, R.string.tool_conditions, R.string.tool_conditions_sub, kind(c, "conditions")},
                {R.drawable.ic_alert, R.string.tool_firstaid, R.string.tool_firstaid_sub, kind(c, "firstaid")},
                {R.drawable.ic_person, R.string.tool_vaccine, R.string.tool_vaccine_sub, kind(c, "vaccine")},
                {R.drawable.ic_heart, R.string.tool_habits, R.string.tool_habits_sub, kind(c, "habits")},
                {R.drawable.ic_check, R.string.tool_seasons, R.string.tool_seasons_sub, kind(c, "seasons")}});
    }

    public static void fillBody(GridLayout grid, Context c) {
        fillRows(grid, c, new Object[][] {
                {R.drawable.ic_person, R.string.life_body, R.string.life_body_sub, life(c, "body")},
                {R.drawable.ic_heart, R.string.life_hr, R.string.life_hr_sub, life(c, "hrzones")},
                {R.drawable.ic_heart, R.string.tool_workout, R.string.tool_workout_sub, act(c, "WorkoutActivity")},
                {R.drawable.ic_timer, R.string.life_fast, R.string.life_fast_sub, life(c, "fasting")},
                {R.drawable.ic_warning, R.string.life_quit, R.string.life_quit_sub, life(c, "quit")},
                {R.drawable.ic_person, R.string.life_blood, R.string.life_blood_sub, life(c, "blood")},
                {R.drawable.ic_eye, R.string.tool_eyeex, R.string.tool_eyeex_sub, kind(c, "eyeex")},
                {R.drawable.ic_timer, R.string.tool_deskex, R.string.tool_deskex_sub, kind(c, "deskex")},
                {R.drawable.ic_settings, R.string.life_conv, R.string.life_conv_sub, life(c, "convert")}});
    }

    public static void fillSafety(GridLayout grid, Context c) {
        fillRows(grid, c, new Object[][] {
                {R.drawable.ic_notif, R.string.tool_emergency, R.string.tool_emergency_sub, kind(c, "emergency")},
                {R.drawable.ic_notif, R.string.med_title, R.string.med_tile_sub, act(c, "MedicineActivity")},
                {R.drawable.ic_person, R.string.tool_medid, R.string.tool_medid_sub, act(c, "MedicalIdActivity")},
                {R.drawable.ic_warning, R.string.tool_label, R.string.tool_label_sub, act(c, "IngredientActivity")}});
    }

    /** Extra self-checks on the Scan tab: questionnaires and simple brain / eye / balance tests. */
    public static void fillMore(GridLayout grid, Context c) {
        fillRows(grid, c, new Object[][] {
                {R.drawable.ic_chat, R.string.q_stress, R.string.q_stress_sub, quiz(c, "stress")},
                {R.drawable.ic_chat, R.string.q_overthink, R.string.q_overthink_sub, quiz(c, "overthink")},
                {R.drawable.ic_timer, R.string.q_sleep, R.string.q_sleep_sub, quiz(c, "sleep")},
                {R.drawable.ic_check, R.string.q_diabetes, R.string.q_diabetes_sub, quiz(c, "diabetes")},
                {R.drawable.ic_heart, R.string.q_heart, R.string.q_heart_sub, quiz(c, "heart")},
                {R.drawable.ic_check, R.string.q_water, R.string.q_water_sub, quiz(c, "hydration")},
                {R.drawable.ic_person, R.string.q_posture, R.string.q_posture_sub, quiz(c, "posture")},
                {R.drawable.ic_chat, R.string.test_memory, R.string.test_memory_sub, act(c, "MemoryActivity")},
                {R.drawable.ic_eye, R.string.test_amsler, R.string.test_amsler_sub, act(c, "AmslerActivity")},
                {R.drawable.ic_person, R.string.test_balance, R.string.test_balance_sub, act(c, "BalanceActivity")},
                {R.drawable.ic_timer, R.string.test_steps, R.string.test_steps_sub, act(c, "StepsActivity")}});
    }

    private static Intent quiz(Context c, String k) {
        return act(c, "QuizActivity").putExtra("kind", k);
    }

    private static Intent life(Context c, String k) {
        return new Intent(c, com.sehatscan360.app.ui.tools.LifeActivity.class)
                .putExtra(com.sehatscan360.app.ui.tools.LifeActivity.KIND, k);
    }

    private static Intent kind(Context c, String k) {
        return new Intent(c, com.sehatscan360.app.ui.tools.InfoActivity.class).putExtra(com.sehatscan360.app.ui.tools.InfoActivity.KIND, k);
    }

    private static void addPlain(GridLayout grid, Context c, int index, int icon, int title, int sub, Intent intent) {
        View v = LayoutInflater.from(c).inflate(R.layout.item_tile, grid, false);
        ((ImageView) v.findViewById(R.id.tileIcon)).setImageResource(icon);
        ((TextView) v.findViewById(R.id.tileTitle)).setText(title);
        ((TextView) v.findViewById(R.id.tileSub)).setText(sub);
        v.setOnClickListener(x -> c.startActivity(intent));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(index / 2), GridLayout.spec(index % 2, 1f));
        lp.width = 0;
        int m = (int) (6 * c.getResources().getDisplayMetrics().density);
        lp.setMargins(m, m, m, m);
        grid.addView(v, lp);
    }

    /** The screen that takes a scan of the given type. */
    public static Intent intentFor(Context c, String type) {
        switch (type) {
            case "cough": return new Intent(c, AudioScanActivity.class).putExtra(AudioScanActivity.EXTRA_MODE, AudioScanActivity.COUGH);
            case "voice": return new Intent(c, AudioScanActivity.class).putExtra(AudioScanActivity.EXTRA_MODE, AudioScanActivity.VOICE);
            case "eyelid": return new Intent(c, EyelidScanActivity.class);
            default: return new Intent(c, HeartScanActivity.class);
        }
    }

    private static void add(GridLayout grid, Context c, int index, int icon, int title, int sub, Intent intent) {
        View v = LayoutInflater.from(c).inflate(R.layout.item_tile, grid, false);
        ((ImageView) v.findViewById(R.id.tileIcon)).setImageResource(icon);
        ((TextView) v.findViewById(R.id.tileTitle)).setText(title);
        ((TextView) v.findViewById(R.id.tileSub)).setText(sub);
        v.setOnClickListener(x -> c.startActivity(intent));
        v.setTag(TYPES[index]);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(index / 2), GridLayout.spec(index % 2, 1f));
        lp.width = 0;
        float d = c.getResources().getDisplayMetrics().density;
        int m = (int) (6 * d);
        lp.setMargins(m, m, m, m);
        grid.addView(v, lp);
    }
}
