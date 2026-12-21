package com.sehatscan360.app.ui.tools;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.LifeCalc;
import com.sehatscan360.app.ui.common.CardUi;
import com.sehatscan360.app.util.Prefs;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;

/** Lifestyle tools in one screen class, chosen by the "kind" extra: body, hrzones, quit, fasting, blood, convert. */
public class LifeActivity extends AppCompatActivity {
    public static final String KIND = "kind";
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private LinearLayout root;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable ticker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        root = findViewById(R.id.cContent);
        String kind = getIntent().getStringExtra(KIND);
        if (kind == null) kind = "body";
        switch (kind) {
            case "hrzones": hrZones(); break;
            case "quit": quit(); break;
            case "fasting": fasting(); break;
            case "blood": blood(); break;
            case "convert": convert(); break;
            default: body(); break;
        }
    }

    @Override
    protected void onDestroy() {
        if (ticker != null) handler.removeCallbacks(ticker);
        super.onDestroy();
    }

    // ------------------------------------------------------------------ helpers

    private void head(String title, String intro) {
        ((TextView) findViewById(R.id.tvCTitle)).setText(title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(intro);
    }

    private EditText field(ViewGroup p, String hint, boolean decimal) {
        TextInputLayout til = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        til.setHint(hint);
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setInputType(decimal ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL : InputType.TYPE_CLASS_NUMBER);
        et.setMaxLines(1);
        til.addView(et);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = CardUi.dp(this, 10);
        p.addView(til, lp);
        return et;
    }

    private static double num(EditText e) {
        try {
            return Double.parseDouble(e.getText().toString().trim().replace(',', '.'));
        } catch (Exception x) {
            return Double.NaN;
        }
    }

    /** Single-choice chips; returns the group. Selected index is read with {@link #selected}. */
    private ChipGroup choice(ViewGroup p, String[] labels, int selectedIndex) {
        ChipGroup g = new ChipGroup(this);
        g.setSingleSelection(true);
        g.setSelectionRequired(true);
        for (int i = 0; i < labels.length; i++) {
            Chip c = new Chip(this);
            c.setText(labels[i]);
            c.setCheckable(true);
            c.setId(View.generateViewId());
            g.addView(c);
            if (i == selectedIndex) c.setChecked(true);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = CardUi.dp(this, 8);
        p.addView(g, lp);
        return g;
    }

    private static int selected(ChipGroup g) {
        int id = g.getCheckedChipId();
        for (int i = 0; i < g.getChildCount(); i++) if (g.getChildAt(i).getId() == id) return i;
        return 0;
    }

    private void pickDate(LocalDate initial, java.util.function.Consumer<LocalDate> done) {
        LocalDate d = initial == null ? LocalDate.now() : initial;
        DatePickerDialog dlg = new DatePickerDialog(this, (v, y, m, day) -> done.accept(LocalDate.of(y, m + 1, day)),
                d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth());
        dlg.getDatePicker().setMaxDate(System.currentTimeMillis());
        dlg.show();
    }

    private LinearLayout results() {
        LinearLayout out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        root.addView(out);
        return out;
    }

    /** Scrolls so the freshly drawn results are visible right under the button. */
    private void reveal(View v) {
        v.post(() -> {
            View p = (View) root.getParent();
            if (p instanceof android.widget.ScrollView) {
                ((android.widget.ScrollView) p).smoothScrollTo(0, root.getTop() + v.getTop() - CardUi.dp(this, 70));
            }
        });
    }

    private void bad(String m) { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); }

    // ------------------------------------------------------------------ body

    private void body() {
        head("Body and waist check", "Waist-to-hip ratio, waist-to-height ratio, ideal weight range and a body-fat estimate. Use a soft tape on bare skin and measure in cm.");
        ChipGroup sex = choice(root, new String[]{"Male", "Female"}, 0);
        EditText h = field(root, "Height (cm)", true), w = field(root, "Waist at the navel (cm)", true),
                hip = field(root, "Hip at the widest point (cm), optional", true), neck = field(root, "Neck below the larynx (cm), optional", true);
        LinearLayout out = results();
        android.widget.Button b = CardUi.button(this, root, "Calculate", false);
        root.removeView(b);
        root.addView(b, root.indexOfChild(out));
        b.setOnClickListener(v -> {
            boolean male = selected(sex) == 0;
            double ht = num(h), wa = num(w), hp = num(hip), nk = num(neck);
            if (!(ht >= 120 && ht <= 230)) { bad("Please enter your height in cm (120 to 230)."); h.requestFocus(); return; }
            if (!(wa >= 40 && wa <= 200)) { bad("Please enter your waist in cm (40 to 200)."); w.requestFocus(); return; }
            boolean hasHip = hp >= 50 && hp <= 200;
            out.removeAllViews();
            String lim = male ? "0.90" : "0.85";
            double wh = LifeCalc.waistToHeight(wa, ht);
            CardUi.card(this, out, String.format(Locale.US, "Waist-to-height ratio %.2f", wh),
                    (wh >= 0.5 ? "A ratio of 0.5 or more suggests extra fat around the belly. Keep your waist under half of your height, which is " + Math.round(ht / 2) + " cm for you."
                            : "Under 0.5, which is good. Keep your waist under " + Math.round(ht / 2) + " cm.")
                            + "\nWhy it matters: belly fat sits around the organs and raises the risk of diabetes, high blood pressure and heart disease more than fat on the hips.",
                    wh >= 0.5 ? R.color.status_amber : R.color.status_green);
            double waistLimit = male ? 94 : 80;
            CardUi.card(this, out, "Waist size " + Math.round(wa) + " cm",
                    wa >= (male ? 102 : 88) ? "This is in the high-risk range (" + (male ? "102" : "88") + " cm or more). Walking 30 to 45 minutes daily, less sugar and fried food, and more vegetables will bring it down. Please also get blood sugar and blood pressure checked."
                    : wa >= waistLimit ? "Slightly above the healthy limit of " + (int) waistLimit + " cm. Small changes now (daily walk, fewer sweets and sodas) prevent bigger problems later."
                    : "Within the healthy limit of " + (int) waistLimit + " cm. Keep it up.",
                    wa >= (male ? 102 : 88) ? R.color.status_red : wa >= waistLimit ? R.color.status_amber : R.color.status_green);
            if (hasHip) {
                double whr = LifeCalc.whr(wa, hp);
                boolean high = LifeCalc.whrHigh(male, whr);
                CardUi.card(this, out, String.format(Locale.US, "Waist-to-hip ratio %.2f", whr),
                        high ? "Higher than the usual limit (" + lim + "). More fat around the belly raises the risk of diabetes and heart disease."
                                : "Within the usual limit (" + lim + ").", high ? R.color.status_amber : R.color.status_green);
            } else {
                CardUi.card(this, out, null, "Tip: add your hip measurement to also get the waist-to-hip ratio.", 0);
            }
            double ideal = LifeCalc.idealWeightKg(male, ht);
            CardUi.card(this, out, String.format(Locale.US, "Ideal weight about %.0f kg", ideal),
                    String.format(Locale.US, "A healthy range is roughly %.0f to %.0f kg for your height. Bone and muscle make real bodies differ, so treat this as a guide.", ideal * 0.9, ideal * 1.1), 0);
            if (nk > 20 && nk < 70 && wa - nk > 5 && (male || (hasHip && hp + wa - nk > 5))) {
                double bf = LifeCalc.bodyFatNavy(male, ht, wa, nk, hasHip ? hp : 0);
                CardUi.card(this, out, String.format(Locale.US, "Body fat about %.0f%%", bf), "Category: " + LifeCalc.bodyFatBand(male, bf) + ". This tape-measure method can be off by several percent.", 0);
            } else {
                CardUi.card(this, out, null, male ? "Add your neck measurement to also get a body-fat estimate." : "Add neck and hip measurements to also get a body-fat estimate.", 0);
            }
            CardUi.card(this, out, "How to measure", "Waist: at the navel, relaxed, after breathing out.\nHip: around the widest part of the buttocks.\nNeck: just below the voice box.\nUse a soft tape, snug but not tight, on light clothing.", 0);
            reveal(out);
        });
    }

    // ------------------------------------------------------------------ heart-rate zones

    private void hrZones() {
        head("Heart-rate zones", "Find the pulse range for easy, fat-burning and hard exercise. The maximum is an estimate for healthy adults.");
        EditText age = field(root, "Your age (years)", false);
        LinearLayout out = results();
        android.widget.Button b = CardUi.button(this, root, "Show zones", false);
        root.removeView(b);
        root.addView(b, root.indexOfChild(out));
        String[] names = {"Zone 1: Very light (warm-up, recovery)", "Zone 2: Light (fat burning, talk easily)", "Zone 3: Moderate (aerobic fitness)", "Zone 4: Hard (speed, breathing heavily)", "Zone 5: Maximum (short bursts only)"};
        int[] colors = {R.color.status_green, R.color.status_green, R.color.status_amber, R.color.status_amber, R.color.status_red};
        b.setOnClickListener(v -> {
            int a = (int) num(age);
            if (a < 10 || a > 90) { bad("Please enter an age from 10 to 90."); return; }
            out.removeAllViews();
            CardUi.card(this, out, "Estimated maximum: " + LifeCalc.maxHr(a) + " beats per minute", "Aim for zones 2 and 3 for most workouts. You can measure your pulse with the Heart scan.", 0);
            for (int z = 1; z <= 5; z++) {
                int[] r = LifeCalc.zone(a, z);
                CardUi.card(this, out, r[0] + " to " + r[1] + " bpm", names[z - 1], colors[z - 1]);
            }
            reveal(out);
            CardUi.card(this, out, null, "Stop and rest if you feel chest pain, dizziness or unusual breathlessness. People with heart disease, high blood pressure or on heart medicines should ask their doctor for their own limits.", 0);
        });
    }

    // ------------------------------------------------------------------ quit smoking

    private void quit() {
        head("Quit smoking", "Pick your quit date and watch your body recover and your savings grow. Every smoke-free day counts.");
        EditText perDay = field(root, "Cigarettes you smoked per day", false), price = field(root, "Price of one pack (Rs)", true);
        long q = Prefs.lng(this, "quit_perday");
        perDay.setText(String.valueOf(q == 0 ? 10 : q));
        long p = Prefs.lng(this, "quit_price");
        price.setText(String.valueOf(p == 0 ? 400 : p));
        LinearLayout out = results();
        android.widget.Button b = CardUi.button(this, root, "Set my quit date", false);
        root.removeView(b);
        root.addView(b, root.indexOfChild(out));
        b.setOnClickListener(v -> {
            double pd = num(perDay), pr = num(price);
            if (!(pd >= 1 && pd <= 100) || !(pr >= 1 && pr <= 5000)) { bad("Please enter cigarettes per day and the pack price."); return; }
            long last = Prefs.lng(this, "quit_day");
            pickDate(last == 0 ? null : LocalDate.ofEpochDay(last), d -> {
                Prefs.put(this, "quit_perday", (long) pd);
                Prefs.put(this, "quit_price", (long) pr);
                Prefs.put(this, "quit_day", d.toEpochDay());
                showQuit(out);
            });
        });
        showQuit(out);
    }

    private void showQuit(LinearLayout out) {
        out.removeAllViews();
        long last = Prefs.lng(this, "quit_day");
        if (last == 0) { CardUi.card(this, out, null, "Set your quit date to begin. If you smoke, naswar, gutka or shisha, quitting any of them helps.", 0); return; }
        LifeCalc.Quit r = LifeCalc.quit(LocalDate.ofEpochDay(last), LocalDate.now(), (int) Math.max(1, Prefs.lng(this, "quit_perday")), Math.max(1, Prefs.lng(this, "quit_price")), 20);
        CardUi.card(this, out, r.days + " days smoke-free", r.avoided + " cigarettes not smoked\nAbout Rs " + Math.round(r.saved) + " saved", R.color.status_green);
        long[] day = {1, 2, 3, 14, 30, 90, 365};
        String[] txt = {"Carbon monoxide in your blood returns to normal", "Nicotine has left your body; taste and smell start to improve", "Breathing feels easier", "Circulation and walking get better", "Coughing and tiredness ease; lungs work better", "Lung function keeps improving", "Your risk of heart disease is about half that of a smoker"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < day.length; i++) sb.append(r.days >= day[i] ? "\u2705 " : "\u2B1C ").append(day[i] == 1 ? "1 day" : day[i] + " days").append(": ").append(txt[i]).append('\n');
        CardUi.card(this, out, "Your recovery", sb.toString().trim(), 0);
        CardUi.card(this, out, "When cravings hit", "Wait 10 minutes, drink water, take 10 slow breaths, walk, chew a clove or fennel seeds, and tell a friend. Ask a doctor about nicotine replacement if it is hard.", 0);
    }

    // ------------------------------------------------------------------ fasting

    private void fasting() {
        head("Fasting timer", "Track a fast and see how long you have gone. Not for children, people with diabetes on medicine, or anyone with a medical condition unless a doctor agrees.");
        String[] goals = {"12 hours", "14 hours", "16 hours", "18 hours"};
        int[] hrs = {12, 14, 16, 18};
        long g = Prefs.lng(this, "fast_goal");
        int gi = 2;
        for (int i = 0; i < hrs.length; i++) if (hrs[i] == g) gi = i;
        ChipGroup chips = choice(root, goals, gi);
        TextView clock = CardUi.text(this, root, "", 44, true, com.google.android.material.R.attr.colorPrimary, false);
        clock.setGravity(android.view.Gravity.CENTER);
        ((LinearLayout.LayoutParams) clock.getLayoutParams()).topMargin = CardUi.dp(this, 16);
        LinearProgressIndicator bar = new LinearProgressIndicator(this);
        bar.setMax(100);
        root.addView(bar);
        TextView stage = CardUi.text(this, root, "", 14, false, com.google.android.material.R.attr.colorOnSurfaceVariant, false);
        ((LinearLayout.LayoutParams) stage.getLayoutParams()).topMargin = CardUi.dp(this, 10);
        android.widget.Button btn = CardUi.button(this, root, "Start fast", false);
        Runnable[] tick = new Runnable[1];
        tick[0] = () -> {
            long start = Prefs.lng(this, "fast_start");
            int goalH = hrs[selected(chips)];
            if (start == 0) {
                clock.setText("00:00:00");
                bar.setProgress(0);
                stage.setText("Choose a goal and tap Start. Drink water, tea or coffee without sugar during the fast.");
                btn.setText("Start fast");
                return;
            }
            long sec = Math.max(0, (System.currentTimeMillis() - start) / 1000);
            clock.setText(String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60));
            bar.setProgress((int) Math.min(100, sec * 100 / (goalH * 3600L)));
            double h = sec / 3600.0;
            stage.setText(h < 4 ? "0 to 4 hours: your body is still digesting the last meal."
                    : h < 12 ? "4 to 12 hours: blood sugar and insulin come down as your body starts using stored energy."
                    : h < goalH ? "Past 12 hours: your body uses more stored fat for energy. You are close to your goal."
                    : "Goal reached! Break your fast gently: dates, water, then a balanced meal. Stop any time you feel unwell.");
            btn.setText("Stop fast");
            handler.postDelayed(tick[0], 1000);
        };
        ticker = tick[0];
        btn.setOnClickListener(v -> {
            handler.removeCallbacks(tick[0]);
            if (Prefs.lng(this, "fast_start") == 0) {
                Prefs.put(this, "fast_start", System.currentTimeMillis());
                Prefs.put(this, "fast_goal", (long) hrs[selected(chips)]);
            } else {
                Prefs.put(this, "fast_start", 0L);
            }
            tick[0].run();
        });
        chips.setOnCheckedStateChangeListener((cg, ids) -> { handler.removeCallbacks(tick[0]); tick[0].run(); });
        tick[0].run();
        CardUi.card(this, root, "Stop the fast and eat if you feel", "dizzy, faint, shaky, very weak, a pounding heart, or confused. People with diabetes can get dangerously low sugar.", R.color.status_red);
    }

    // ------------------------------------------------------------------ blood groups

    private void blood() {
        head("Blood groups and donation", "Pick a blood group to see who it can donate to and receive from (red blood cells).");
        ChipGroup chips = choice(root, LifeCalc.GROUPS, 1);
        LinearLayout out = results();
        chips.setOnCheckedStateChangeListener((g, ids) -> showBlood(out, LifeCalc.GROUPS[selected(chips)]));
        showBlood(out, LifeCalc.GROUPS[1]);
    }

    private void showBlood(LinearLayout out, String g) {
        out.removeAllViews();
        StringBuilder to = new StringBuilder(), from = new StringBuilder();
        for (String o : LifeCalc.GROUPS) {
            if (LifeCalc.canDonate(g, o)) to.append(o).append("  ");
            if (LifeCalc.canDonate(o, g)) from.append(o).append("  ");
        }
        CardUi.card(this, out, g + " can give to", to.toString().trim(), R.color.status_green);
        CardUi.card(this, out, g + " can receive from", from.toString().trim(), R.color.status_green);
        CardUi.card(this, out, "Who can donate blood (usual rules)", "\u2022 age 18 to 60 and weight at least 50 kg\n\u2022 haemoglobin at least 12.5 g/dL\n\u2022 healthy that day, no fever, cold or antibiotics\n\u2022 men can donate about every 3 months, women about every 4 months\n\u2022 not after a recent tattoo, piercing, surgery or if you have hepatitis or HIV\n\nThe blood bank doctor decides on the day. Donating is safe and the body replaces the blood within weeks.", 0);
        CardUi.card(this, out, null, "In an emergency doctors choose blood by testing and cross-matching. This table is only for general knowledge.", 0);
    }

    // ------------------------------------------------------------------ converters

    private void convert() {
        head("Unit converter", "Type in either box. Handy for lab reports and thermometers.");
        pair("Blood sugar", "mg/dL", "mmol/L", LifeCalc::mgdlToMmol, LifeCalc::mmolToMgdl);
        pair("Temperature", "\u00B0C", "\u00B0F", LifeCalc::cToF, LifeCalc::fToC);
        pair("Weight", "kg", "lb", LifeCalc::kgToLb, LifeCalc::lbToKg);
        pair("Cholesterol", "mg/dL", "mmol/L", LifeCalc::cholMgdlToMmol, x -> x * 38.67);
        pair("Height", "cm", "inches", x -> x / 2.54, x -> x * 2.54);
    }

    private void pair(String title, String ua, String ub, DoubleUnaryOperator ab, DoubleUnaryOperator ba) {
        LinearLayout card = CardUi.card(this, root, title, null, 0);
        EditText a = field(card, ua, true), b = field(card, ub, true);
        final boolean[] busy = {false};
        a.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int c, int n) { }
            @Override public void onTextChanged(CharSequence s, int i, int c, int n) { }
            @Override public void afterTextChanged(Editable e) {
                if (busy[0]) return;
                double v = num(a);
                busy[0] = true;
                b.setText(Double.isNaN(v) ? "" : String.format(Locale.US, "%.2f", ab.applyAsDouble(v)));
                busy[0] = false;
            }
        });
        b.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int c, int n) { }
            @Override public void onTextChanged(CharSequence s, int i, int c, int n) { }
            @Override public void afterTextChanged(Editable e) {
                if (busy[0]) return;
                double v = num(b);
                busy[0] = true;
                a.setText(Double.isNaN(v) ? "" : String.format(Locale.US, "%.2f", ba.applyAsDouble(v)));
                busy[0] = false;
            }
        });
    }
}
