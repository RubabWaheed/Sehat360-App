package com.sehatscan360.app.ml;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Self-check questionnaires (stress, sleep, diabetes risk, heart habits, hydration, posture). Awareness only. Pure Java. */
public final class Quizzes {
    private Quizzes() {}

    public static final class Q {
        public final String text;
        public final String[] options;
        public final int[] points;

        Q(String text, String[] options, int[] points) {
            this.text = text;
            this.options = options;
            this.points = points;
        }
    }

    public static final class Quiz {
        public final String id, title, intro;
        public final List<Q> questions = new ArrayList<>();
        final int[] cuts; // level boundaries: score < cuts[0] -> level 0, < cuts[1] -> 1, else 2
        final String[] heads, advice;
        final String[][] tips;

        Quiz(String id, String title, String intro, int[] cuts, String[] heads, String[] advice, String[][] tips) {
            this.id = id;
            this.title = title;
            this.intro = intro;
            this.cuts = cuts;
            this.heads = heads;
            this.advice = advice;
            this.tips = tips;
        }

        Quiz q(String t, String[] o, int... p) {
            if (o.length != p.length) throw new IllegalArgumentException(t);
            questions.add(new Q(t, o, p));
            return this;
        }

        public int max() {
            int m = 0;
            for (Q q : questions) { int b = 0; for (int p : q.points) b = Math.max(b, p); m += b; }
            return m;
        }
    }

    public static final class Result {
        public final int score, max, level;
        public final String headline, advice;
        public final List<String> tips;

        Result(int score, int max, int level, String headline, String advice, List<String> tips) {
            this.score = score;
            this.max = max;
            this.level = level;
            this.headline = headline;
            this.advice = advice;
            this.tips = tips;
        }
    }

    /** answers[i] is the index of the chosen option for question i. */
    public static Result score(Quiz z, int[] answers) {
        int total = 0;
        for (int i = 0; i < z.questions.size(); i++) {
            Q q = z.questions.get(i);
            int a = answers != null && i < answers.length ? answers[i] : 0;
            if (a < 0 || a >= q.points.length) a = 0;
            total += q.points[a];
        }
        int lvl = total < z.cuts[0] ? 0 : total < z.cuts[1] ? 1 : 2;
        return new Result(total, z.max(), lvl, z.heads[lvl], z.advice[lvl], Arrays.asList(z.tips[lvl]));
    }

    private static final String[] FREQ = {"Never", "Sometimes", "Often", "Very often"};
    private static final Map<String, Quiz> ALL = new LinkedHashMap<>();

    public static Quiz get(String id) { return ALL.containsKey(id) ? ALL.get(id) : ALL.get("stress"); }

    static {
        ALL.put("stress", new Quiz("stress", "Stress check",
                "Four questions about the last month. It shows how stressed you may feel. It is not a diagnosis.",
                new int[]{5, 10},
                new String[]{"Low stress", "Moderate stress", "High stress"},
                new String[]{"You seem to be coping well. Keep the habits that help you.",
                        "You are feeling some pressure. Small daily habits can bring it down.",
                        "You are under a lot of stress. Please do not carry it alone."},
                new String[][]{
                        {"Keep your sleep, prayer and exercise routines.", "Spend time with people you love."},
                        {"Breathe slowly: in for 4, out for 6, for 2 minutes (try Calm breathing).", "Walk outside for 20 minutes daily.", "Write down what worries you and pick one small step.", "Cut tea and coffee after 4 pm and sleep on time."},
                        {"Talk to someone you trust today: a family member, friend or elder.", "Slow breathing, prayer and a walk can ease the body's alarm. Do them daily.", "Speak to a doctor or counsellor if this has lasted weeks, affects your sleep, work or appetite.", "If you ever feel like harming yourself, tell someone and call a helpline or go to the nearest hospital right away."}})
                .q("In the last month, how often did you feel unable to control the important things in your life?", FREQ, 0, 1, 3, 4)
                .q("How often did you feel confident about handling your personal problems?", new String[]{"Very often", "Often", "Sometimes", "Never"}, 0, 1, 3, 4)
                .q("How often did you feel that things were going your way?", new String[]{"Very often", "Often", "Sometimes", "Never"}, 0, 1, 3, 4)
                .q("How often did you feel that difficulties were piling up so high you could not overcome them?", FREQ, 0, 1, 3, 4));

        ALL.put("sleep", new Quiz("sleep", "Sleep check",
                "Eight questions about your usual sleep. Higher score means more sleep trouble.",
                new int[]{6, 12},
                new String[]{"Healthy sleep habits", "Sleep needs attention", "Poor sleep"},
                new String[]{"Your sleep habits look healthy.",
                        "Some habits are costing you rest. A few changes can help a lot.",
                        "Your sleep is suffering. Long-term poor sleep affects the heart, sugar, mood and memory."},
                new String[][]{
                        {"Keep a fixed bedtime and wake time, even on holidays.", "Get morning sunlight."},
                        {"Fix your sleep and wake time within 30 minutes every day.", "No screens in the last hour; keep your phone away from the bed.", "No tea, coffee or cola after 4 pm and a light dinner.", "A short evening walk helps; avoid long daytime naps."},
                        {"Follow the habits above for 2 weeks: fixed times, no screens, no caffeine late, dark and cool room.", "If you snore loudly or stop breathing in your sleep, or feel very sleepy in the day, see a doctor about sleep apnoea.", "If poor sleep lasts more than 3 weeks or comes with low mood or worry, please see a doctor."}})
                .q("How many hours do you usually sleep?", new String[]{"7 to 9", "6 to 7 or 9 to 10", "5 to 6", "Under 5"}, 0, 1, 2, 3)
                .q("How long does it take you to fall asleep?", new String[]{"Under 20 minutes", "20 to 40 minutes", "40 to 60 minutes", "More than an hour"}, 0, 1, 2, 3)
                .q("How often do you wake up at night and struggle to go back to sleep?", FREQ, 0, 1, 2, 3)
                .q("Do you feel tired or sleepy during the day?", FREQ, 0, 1, 2, 3)
                .q("Do you use your phone or TV in bed before sleeping?", new String[]{"No", "Sometimes", "Most nights", "Every night"}, 0, 1, 2, 3)
                .q("Do you drink tea, coffee or cola after 4 pm?", new String[]{"No", "Sometimes", "Most days", "Every day"}, 0, 1, 2, 3)
                .q("Does anyone say you snore loudly or stop breathing in your sleep?", new String[]{"No", "Sometimes snore", "Loud snoring", "Pauses in breathing"}, 0, 1, 2, 3)
                .q("Is your bedtime regular (within 1 hour every day)?", new String[]{"Yes, always", "Mostly", "Rarely", "Never"}, 0, 1, 2, 3));

        ALL.put("diabetes", new Quiz("diabetes", "Diabetes risk check",
                "A simple risk-awareness questionnaire. It is not a test. Only a blood test can tell if you have diabetes.",
                new int[]{6, 12},
                new String[]{"Lower risk", "Moderate risk", "Higher risk"},
                new String[]{"Your answers suggest a lower risk. Keep up your healthy habits.",
                        "You have some risk factors. Prevention works best at this stage.",
                        "You have several risk factors. Please get a fasting sugar or HbA1c test soon."},
                new String[][]{
                        {"Stay active and keep your weight steady.", "Get a sugar test every 3 years after age 35."},
                        {"Walk 30 minutes, 5 days a week.", "Cut sugary drinks and sweets, choose whole wheat roti and more vegetables.", "Get a fasting sugar test once a year.", "Aim to lose 5 percent of body weight if overweight."},
                        {"Book a fasting blood sugar and HbA1c test with your doctor.", "Cut sugary drinks, sweets and white rice portions, and walk daily.", "Watch for increased thirst, frequent urination, tiredness, blurred vision or slow healing wounds and see a doctor if they appear."}})
                .q("Your age", new String[]{"Under 35", "35 to 44", "45 to 54", "55 or more"}, 0, 1, 2, 3)
                .q("Does a parent, brother or sister have diabetes?", new String[]{"No", "Yes, a distant relative", "Yes, a parent or sibling"}, 0, 1, 3)
                .q("Your waist (at the navel)", new String[]{"Men under 94 cm, women under 80 cm", "Men 94 to 102 cm, women 80 to 88 cm", "Men over 102 cm, women over 88 cm"}, 0, 2, 4)
                .q("How active are you?", new String[]{"30 minutes of walking or exercise most days", "A little, a few times a week", "Almost never"}, 0, 1, 3)
                .q("Do you eat vegetables or fruit every day?", new String[]{"Yes, every day", "Some days", "Rarely"}, 0, 1, 2)
                .q("How often do you have sweets, sugary drinks or white rice in big portions?", new String[]{"Rarely", "Several times a week", "Daily"}, 0, 1, 3)
                .q("Have you ever been told you have high blood pressure or high blood sugar?", new String[]{"No", "Yes, high blood pressure", "Yes, high sugar once"}, 0, 2, 4)
                .q("Do you feel very thirsty, urinate often, or get tired easily?", new String[]{"No", "Sometimes", "Yes, often"}, 0, 1, 3));

        ALL.put("heart", new Quiz("heart", "Heart-health habits",
                "How kind are your daily habits to your heart? Not a diagnosis. Chest pain needs a doctor, not a quiz.",
                new int[]{6, 12},
                new String[]{"Heart-friendly habits", "Room to improve", "Several risk habits"},
                new String[]{"Your habits are good for your heart.",
                        "Some habits are raising your heart risk. Changing them helps quickly.",
                        "Several habits raise your heart risk. Start with one change this week."},
                new String[][]{
                        {"Keep walking and eating vegetables.", "Check blood pressure and cholesterol once a year after 40."},
                        {"Walk briskly 30 minutes daily.", "Use less salt, fewer fried foods and less ghee.", "Check your blood pressure and cholesterol.", "Manage stress and sleep 7 to 8 hours."},
                        {"Quit smoking, naswar and gutka: the single biggest change.", "Get blood pressure, sugar and cholesterol checked soon.", "Replace fried and fast food with home-cooked meals; walk daily.", "Go to emergency right away for chest pain, pain spreading to the arm or jaw, sweating or breathlessness."}})
                .q("Do you smoke, chew gutka or naswar, or use shisha?", new String[]{"Never", "Used to, quit", "Sometimes", "Daily"}, 0, 0, 2, 4)
                .q("How much do you exercise or walk?", new String[]{"30 minutes most days", "A few times a week", "Rarely"}, 0, 1, 3)
                .q("How often do you eat fried, fast or very oily food?", new String[]{"Rarely", "Once or twice a week", "Most days"}, 0, 1, 3)
                .q("How much salt do you add or eat (pickles, namkeen, extra salt on food)?", new String[]{"Little", "Average", "A lot"}, 0, 1, 3)
                .q("Has anyone in your close family had a heart attack before age 55?", new String[]{"No", "Not sure", "Yes"}, 0, 1, 2)
                .q("Do you know your blood pressure is normal (checked in the last year)?", new String[]{"Yes, normal", "Not checked", "It is high"}, 0, 1, 3)
                .q("Your belly size", new String[]{"Slim", "Slightly big", "Big"}, 0, 1, 3)
                .q("How is your stress and sleep?", new String[]{"Good", "So-so", "Poor"}, 0, 1, 2));

        ALL.put("hydration", new Quiz("hydration", "Hydration check",
                "Are you drinking enough? Check your signs.",
                new int[]{4, 8},
                new String[]{"Well hydrated", "A little dry", "Probably dehydrated"},
                new String[]{"Your body seems well hydrated.",
                        "You may not be drinking enough water.",
                        "You show several signs of dehydration."},
                new String[][]{
                        {"Keep sipping water through the day.", "Drink more in hot weather and when exercising."},
                        {"Aim for 8 glasses (2 litres) daily, more in summer.", "Keep a bottle near you and drink a glass on waking and before each meal.", "Aim for pale straw-coloured urine."},
                        {"Drink a glass of water now, then a glass every hour, and ORS if you have been sweating, vomiting or have loose motions.", "Cut down on tea, coffee and fizzy drinks.", "See a doctor if you feel dizzy, confused, have a fast heartbeat, or cannot pass urine for 8 hours."}})
                .q("What is the colour of your urine?", new String[]{"Pale yellow", "Yellow", "Dark yellow or amber"}, 0, 1, 3)
                .q("How many glasses of water do you drink?", new String[]{"8 or more", "4 to 7", "Under 4"}, 0, 1, 3)
                .q("Do you often have a dry mouth or lips?", new String[]{"No", "Sometimes", "Often"}, 0, 1, 2)
                .q("Headaches or dizziness during the day?", new String[]{"No", "Sometimes", "Often"}, 0, 1, 2)
                .q("How many cups of tea, coffee or cola do you have?", new String[]{"0 to 2", "3 to 4", "5 or more"}, 0, 1, 2)
                .q("Do you sweat a lot or work outside in heat?", new String[]{"No", "Sometimes", "Daily"}, 0, 1, 2));

        ALL.put("posture", new Quiz("posture", "Posture and screen check",
                "Long hours sitting and looking at screens strain your neck, back and eyes.",
                new int[]{5, 10},
                new String[]{"Good habits", "Some strain", "High strain"},
                new String[]{"Your posture and screen habits are fine.",
                        "You are starting to strain your body.",
                        "Your body is under a lot of strain from sitting and screens."},
                new String[][]{
                        {"Keep taking short breaks and stay active."},
                        {"Take a stand-up break every 45 minutes (see Desk stretches).", "Raise your screen to eye level and sit with your back supported.", "Follow 20-20-20 for your eyes."},
                        {"Break up sitting every 30 to 45 minutes and do the Desk stretches daily.", "Fix your desk: screen at eye level an arm's length away, feet flat, back supported.", "Do the Eye exercises. See a doctor if you have numbness, weakness or pain that does not settle."}})
                .q("How many hours do you sit or use screens daily?", new String[]{"Under 4", "4 to 8", "More than 8"}, 0, 1, 3)
                .q("Do you get neck or shoulder pain?", new String[]{"No", "Sometimes", "Often"}, 0, 1, 2)
                .q("Do you get lower-back pain?", new String[]{"No", "Sometimes", "Often"}, 0, 1, 2)
                .q("Do you take a break from sitting at least every hour?", new String[]{"Yes", "Sometimes", "Never"}, 0, 1, 2)
                .q("Do your eyes feel tired, dry or strained after screens?", new String[]{"No", "Sometimes", "Often"}, 0, 1, 2)
                .q("Do you look down at your phone for long periods?", new String[]{"Rarely", "Sometimes", "Many hours"}, 0, 1, 2)
                .q("Do you exercise or walk daily?", new String[]{"Yes", "Sometimes", "Never"}, 0, 1, 2));
        ALL.put("overthink", new Quiz("overthink", "Overthinking check",
                "Seven questions about how your mind behaves. Higher score means more looping thoughts. Not a diagnosis.",
                new int[]{6, 12},
                new String[]{"Mostly calm thinking", "Some overthinking", "Frequent overthinking"},
                new String[]{"Your mind is mostly calm. Keep your routines.",
                        "You overthink at times. The tools in this app can help.",
                        "Overthinking is taking a lot of your energy. You deserve relief and support."},
                new String[][]{
                        {"Keep your prayer, sleep and walking routines.", "Write down worries before they build up."},
                        {"Try the Worry journal and set a 15 minute daily worry time.", "Practise slow breathing and 5-4-3-2-1 grounding.", "Walk for 15 minutes and keep a regular sleep time.", "Read the Overthinking help guide."},
                        {"Start with the Worry journal and Overthinking help every day for 2 weeks.", "Talk to someone you trust about what is on your mind.", "Cut late-night phone use and caffeine.", "Please speak to a doctor or counsellor, especially if sleep, appetite or work are affected, or if you feel hopeless. If you ever think of harming yourself, tell someone and get help immediately."}})
                .q("How often do you replay past conversations or mistakes in your head?", FREQ, 0, 1, 2, 3)
                .q("How often do you worry about things that have not happened yet?", FREQ, 0, 1, 2, 3)
                .q("How often do you imagine the worst possible outcome?", FREQ, 0, 1, 2, 3)
                .q("Does your mind keep going when you try to sleep?", FREQ, 0, 1, 2, 3)
                .q("How hard is it to stop a worrying thought once it starts?", new String[]{"Easy", "A little hard", "Hard", "Almost impossible"}, 0, 1, 2, 3)
                .q("Do you find it hard to make decisions because you keep thinking about every outcome?", FREQ, 0, 1, 2, 3)
                .q("Do your worries cause tiredness, headaches, a tight chest or stomach trouble?", FREQ, 0, 1, 2, 3));
    }
}
