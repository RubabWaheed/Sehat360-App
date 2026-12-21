package com.sehatscan360.app.ml;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Offline health guide that answers in English, Roman Urdu or Urdu script.
 *
 * It is NOT a language model. It matches the question against a hand-written knowledge base
 * (assets/health_kb.txt) and replies with the best topic in the language the person used.
 * Emergencies and self-harm are checked first. The class is plain Java so it can be unit tested.
 */
public final class HealthAssistant {
    public static final int AUTO = 0, EN = 1, RU = 2, UR = 3;

    /** One knowledge-base entry. */
    static final class Topic {
        final String id;
        final List<String> keys = new ArrayList<>();
        final String[] text = new String[] {"", "", ""}; // en, ru, ur

        Topic(String id) { this.id = id; }
    }

    /** What the assistant knows about the person's own scans (all optional). */
    public static final class Ctx {
        public int scans;
        public int bpm;            // latest heart rate, 0 = none
        public String lastType = "";
        public String lastLevel = "";
        public int lastDaysAgo;
    }

    /** The answer plus a few facts the screen may want. */
    public static final class Reply {
        public final String text;
        public final String topic;
        public final int lang;     // EN, RU or UR
        public final boolean urgent;

        Reply(String text, String topic, int lang, boolean urgent) {
            this.text = text;
            this.topic = topic;
            this.lang = lang;
            this.urgent = urgent;
        }
    }

    private final Map<String, Topic> topics = new LinkedHashMap<>();

    private HealthAssistant() {}

    public int topicCount() { return topics.size(); }

    // ------------------------------------------------------------------ parsing

    public static HealthAssistant parse(Reader reader) throws IOException {
        HealthAssistant a = new HealthAssistant();
        BufferedReader br = reader instanceof BufferedReader ? (BufferedReader) reader : new BufferedReader(reader);
        Topic cur = null;
        int sec = -1;
        String line;
        while ((line = br.readLine()) != null) {
            if (line.startsWith("\uFEFF")) line = line.substring(1);
            if (line.startsWith("#")) continue;
            if (line.startsWith("@topic ")) {
                cur = new Topic(line.substring(7).trim());
                a.topics.put(cur.id, cur);
                sec = -1;
            } else if (cur == null) {
                continue;
            } else if (line.startsWith("keys:")) {
                for (String k : line.substring(5).split("\\|")) {
                    String n = normalize(k);
                    if (!n.isEmpty()) cur.keys.add(n);
                }
                sec = -1;
            } else if (line.startsWith("en:")) {
                sec = 0;
                cur.text[0] = line.substring(3).trim();
            } else if (line.startsWith("ru:")) {
                sec = 1;
                cur.text[1] = line.substring(3).trim();
            } else if (line.startsWith("ur:")) {
                sec = 2;
                cur.text[2] = line.substring(3).trim();
            } else if (sec >= 0 && !line.trim().isEmpty()) {
                cur.text[sec] = cur.text[sec] + "\n" + line.trim();
            }
        }
        return a;
    }

    // ------------------------------------------------------------------ text helpers

    /** Lower-case, unify Urdu letter variants and apostrophes, collapse spaces. */
    static String normalize(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\u064A': case '\u0649': c = '\u06CC'; break; // ي ى -> ی
                case '\u0643': c = '\u06A9'; break;                 // ك -> ک
                case '\u06C3': c = '\u06C1'; break;
                case '\u2019': case '\u2018': case '`': c = '\''; break;
                default: break;
            }
            if (c >= '\u064B' && c <= '\u065F') continue; // Arabic diacritics
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString().trim().replaceAll("\\s+", " ");
    }

    private static List<String> words(String q) {
        List<String> out = new ArrayList<>();
        StringBuilder w = new StringBuilder();
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '\'') {
                w.append(c);
            } else if (w.length() > 0) {
                out.add(w.toString());
                w.setLength(0);
            }
        }
        if (w.length() > 0) out.add(w.toString());
        return out;
    }

    private static final Set<String> RU_WORDS = new HashSet<>(Arrays.asList(
            "mujhe", "mujhay", "mujhko", "mera", "meri", "mere", "hai", "hain", "hoon", "nahi", "nahin", "kya",
            "kyun", "kyu", "kaise", "kaisay", "kia", "kitna", "kitni", "kitne", "bukhar", "khansi", "dard", "pait",
            "aur", "ko", "ka", "ki", "ke", "mein", "raha", "rahi", "rahe", "karna", "karein", "karen", "kare",
            "bohat", "bohot", "bahut", "zyada", "ziada", "tabiyat", "dawai", "dawa", "ilaj", "sehat", "jaldi", "wala",
            "wali", "chahiye", "chahie", "sakta", "sakti", "lagta", "lagti", "hota", "hoti", "gaya", "gayi", "peshab",
            "neend", "bhook", "pyas", "thakan", "ghabrahat", "salam", "salaam", "assalam", "assalamualaikum", "aoa",
            "shukriya", "shukria", "aap", "tum", "apna", "apni", "kab", "kahan", "koi", "thora", "thoda", "abhi",
            "bacha", "bachay", "khana", "paani", "pani", "kamzori", "warzish", "wazan", "batao", "bataein", "bataye",
            "btao", "krna", "kro", "kren", "hy", "hn", "han", "nhi", "kesy", "kese", "kyun"));

    private static final Set<String> EN_WORDS = new HashSet<>(Arrays.asList(
            "the", "is", "what", "how", "can", "i", "have", "my", "should", "do", "does", "are", "why", "when",
            "with", "and", "you", "me", "am", "feel", "feeling", "been", "any", "there", "for", "to", "of", "it",
            "a", "an", "tips", "please", "help", "about", "good", "bad", "normal", "high", "low"));

    /** Returns UR, RU or EN when the text shows a clear sign of that language, otherwise AUTO. */
    public static int detect(String text) {
        String q = normalize(text);
        int urdu = 0, letters = 0;
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (c >= '\u0600' && c <= '\u06FF') urdu++;
            }
        }
        if (letters > 0 && urdu >= 2 && urdu * 3 >= letters) return UR;
        int ru = 0, en = 0;
        for (String w : words(q)) {
            if (RU_WORDS.contains(w)) ru++;
            if (EN_WORDS.contains(w)) en++;
        }
        if (ru > 0 && ru >= en) return RU;
        if (en > 0) return EN;
        return AUTO;
    }

    private static boolean keyMatches(String key, String q, Set<String> wordSet) {
        if (key.length() <= 3) return wordSet.contains(key);
        return q.contains(key);
    }

    private int score(Topic t, String q, Set<String> wordSet) {
        int s = 0;
        for (String k : t.keys) if (keyMatches(k, q, wordSet)) s += k.length();
        return s;
    }

    // ------------------------------------------------------------------ answering

    /**
     * @param forced  AUTO, EN, RU or UR chosen in the language chips
     * @param lastLang language of the previous answer, used when this message has no language signal
     */
    public Reply answer(String question, int forced, int lastLang, Ctx ctx) {
        String q = normalize(question);
        int det = detect(q);
        int lang = forced != AUTO ? forced : det != AUTO ? det : (lastLang == AUTO ? EN : lastLang);
        Set<String> wordSet = new HashSet<>(words(q));

        Topic selfHarm = topics.get("_selfharm");
        if (selfHarm != null && score(selfHarm, q, wordSet) > 0) {
            return new Reply(pick(selfHarm, lang), selfHarm.id, lang, true);
        }
        Topic emergency = topics.get("_emergency");
        if (emergency != null && score(emergency, q, wordSet) > 0) {
            return new Reply(pick(emergency, lang), emergency.id, lang, true);
        }

        if (isPersonal(q, wordSet)) {
            return new Reply(personal(ctx, lang), "_personal", lang, false);
        }

        Topic best = null;
        int bestScore = 0;
        for (Topic t : topics.values()) {
            if (t.id.equals("_selfharm") || t.id.equals("_emergency")
                    || t.id.equals("_fallback") || t.id.equals("_disclaimer")) continue;
            int s = score(t, q, wordSet);
            int need = t.id.startsWith("_") ? 2 : 4;
            if (s >= need && s > bestScore) {
                best = t;
                bestScore = s;
            }
        }
        if (best == null) {
            Topic fb = topics.get("_fallback");
            return new Reply(fb == null ? "" : pick(fb, lang), "_fallback", lang, false);
        }
        String body = pick(best, lang);
        if (!best.id.startsWith("_")) {
            Topic d = topics.get("_disclaimer");
            if (d != null) body = body + "\n\n" + pick(d, lang);
        }
        return new Reply(body, best.id, lang, false);
    }

    private static String pick(Topic t, int lang) {
        String s = t.text[lang == RU ? 1 : lang == UR ? 2 : 0];
        if (s.isEmpty()) s = t.text[0];
        return s;
    }

    // ------------------------------------------------------------------ personal answers

    private static final String[] PERSONAL_KEYS = {
            "my last scan", "my scans", "my scan", "my result", "my report", "my heart rate", "my bpm", "my pulse",
            "last scan", "pichla scan", "mera scan", "meri report", "mera result", "meri dhadkan", "mera pulse",
            "meri scan", "mera nateeja", "میرا اسکین", "میری رپورٹ", "میری دھڑکن", "میرا نتیجہ", "پچھلا اسکین",
            "آخری اسکین", "aakhri scan", "akhri scan"};

    private static boolean isPersonal(String q, Set<String> wordSet) {
        if (wordSet.contains("how") || wordSet.contains("kaise") || wordSet.contains("kese") || q.contains("کیسے")) {
            return false; // "how do I scan" is a how-to question, not a request for results
        }
        for (String k : PERSONAL_KEYS) if (q.contains(normalize(k))) return true;
        return false;
    }

    private static String typeName(String type, int lang) {
        switch (type == null ? "" : type) {
            case "heart": return lang == UR ? "دل کی دھڑکن" : lang == RU ? "dil ki dhadkan" : "heart rate";
            case "cough": return lang == UR ? "کھانسی" : lang == RU ? "khansi" : "cough";
            case "eyelid": return lang == UR ? "پپوٹا (خون کی کمی کا اشارہ)" : lang == RU ? "palak (khoon ki kami ka ishara)" : "eyelid";
            case "voice": return lang == UR ? "آواز" : lang == RU ? "awaaz" : "voice";
            case "reaction": return lang == UR ? "ری ایکشن ٹیسٹ" : lang == RU ? "reaction test" : "reaction test";
            case "breathhold": return lang == UR ? "سانس روکنے کا ٹیسٹ" : lang == RU ? "saans rokne ka test" : "breath-hold test";
            case "vision": return lang == UR ? "نظر کا ٹیسٹ" : lang == RU ? "nazar ka test" : "vision test";
            case "hearing": return lang == UR ? "سماعت کا ٹیسٹ" : lang == RU ? "sama'at ka test" : "hearing test";
            default: return type == null || type.isEmpty() ? "scan" : type;
        }
    }

    private static String levelName(String level, int lang) {
        if ("green".equals(level)) return lang == UR ? "ٹھیک لگ رہا ہے" : lang == RU ? "theek lag raha hai" : "looks fine";
        if ("amber".equals(level)) return lang == UR ? "دوبارہ چیک کریں" : lang == RU ? "dobara check karein" : "worth re-checking";
        if ("red".equals(level)) return lang == UR ? "ڈاکٹر کو دکھائیں" : lang == RU ? "doctor ko dikhayen" : "see a doctor";
        return lang == UR ? "نامکمل" : lang == RU ? "adhoora" : "inconclusive";
    }

    static String personal(Ctx ctx, int lang) {
        if (ctx == null || ctx.scans == 0) {
            return lang == UR ? "ابھی آپ کا کوئی اسکین محفوظ نہیں۔ اسکین ٹیب میں جا کر پہلا اسکین کریں، پھر میں اسے سمجھا دوں گا۔"
                    : lang == RU ? "Abhi aap ka koi scan mehfooz nahi. Scan tab mein ja kar pehla scan karein, phir main use samjha dunga."
                    : "You do not have any saved scans yet. Open the Scan tab and do your first scan, then I can explain it.";
        }
        StringBuilder sb = new StringBuilder();
        String when = ctx.lastDaysAgo <= 0 ? (lang == UR ? "آج" : lang == RU ? "aaj" : "today")
                : ctx.lastDaysAgo + (lang == UR ? " دن پہلے" : lang == RU ? " din pehle" : " day(s) ago");
        if (lang == UR) {
            sb.append("آپ کے ").append(ctx.scans).append(" اسکین محفوظ ہیں۔ آخری: ")
                    .append(typeName(ctx.lastType, lang)).append(" (").append(when).append(") – ")
                    .append(levelName(ctx.lastLevel, lang)).append("۔");
        } else if (lang == RU) {
            sb.append("Aap ke ").append(ctx.scans).append(" scan mehfooz hain. Aakhri: ")
                    .append(typeName(ctx.lastType, lang)).append(" (").append(when).append(") - ")
                    .append(levelName(ctx.lastLevel, lang)).append(".");
        } else {
            sb.append("You have ").append(ctx.scans).append(" saved scans. Latest: ")
                    .append(typeName(ctx.lastType, lang)).append(" (").append(when).append(") - ")
                    .append(levelName(ctx.lastLevel, lang)).append(".");
        }
        if (ctx.bpm > 0) {
            sb.append("\n\n").append(bpmNote(ctx.bpm, lang));
        }
        sb.append("\n\n").append(lang == UR ? "یہ اسکین اندازہ ہیں، تشخیص نہیں۔ فکر ہو تو ڈاکٹر سے ملیں۔"
                : lang == RU ? "Ye scan andaza hain, tashkhees nahi. Fikar ho to doctor se milein."
                : "Scans are estimates, not a diagnosis. If you are worried, please see a doctor.");
        return sb.toString();
    }

    static String bpmNote(int bpm, int lang) {
        int zone = bpm < 50 ? 0 : bpm <= 100 ? 1 : 2;
        if (lang == UR) {
            String z = zone == 0 ? "نارمل سے کم (50 سے نیچے)" : zone == 1 ? "عام حد (50 سے 100) میں" : "عام سے زیادہ (100 سے اوپر)";
            return "آپ کی آخری دھڑکن " + bpm + " bpm تھی، یعنی " + z + "۔ " + (zone == 1
                    ? "آرام کی حالت میں یہ عموماً ٹھیک سمجھی جاتی ہے۔"
                    : "ورزش، چائے/کافی، گھبراہٹ یا بخار سے بھی بدل سکتی ہے۔ پانچ منٹ آرام کے بعد دوبارہ ناپیں؛ چکر، سینے میں درد یا سانس کی دقت ہو تو فوراً ڈاکٹر کو دکھائیں۔");
        }
        if (lang == RU) {
            String z = zone == 0 ? "kam (50 se neeche)" : zone == 1 ? "aam hadd (50 se 100) mein" : "zyada (100 se upar)";
            return "Aap ki aakhri dhadkan " + bpm + " bpm thi, yaani " + z + ". " + (zone == 1
                    ? "Aaram ki halat mein ye aam taur par theek samjhi jati hai."
                    : "Warzish, chai/coffee, ghabrahat ya bukhar se bhi badal sakti hai. 5 minute aaram ke baad dobara naapein; chakkar, seene mein dard ya saans ki dikkat ho to foran doctor ko dikhayen.");
        }
        String z = zone == 0 ? "below the usual range (under 50)" : zone == 1 ? "in the usual range (50 to 100)" : "above the usual range (over 100)";
        return "Your last heart rate was " + bpm + " bpm, which is " + z + ". " + (zone == 1
                ? "At rest this is generally considered normal."
                : "Exercise, tea/coffee, anxiety or fever can change it. Measure again after 5 minutes of rest; if you have dizziness, chest pain or breathlessness, see a doctor urgently.");
    }

    // ------------------------------------------------------------------ suggestion chips

    public static String[] suggestions(int lang) {
        switch (lang) {
            case UR:
                return new String[] {"مجھے بخار ہے", "سر درد کا علاج", "نیند نہیں آتی", "صحت مند خوراک",
                        "بلڈ پریشر کیا ہے", "میرا آخری اسکین", "ورزش کیسے کروں"};
            case RU:
                return new String[] {"Mujhe bukhar hai", "Sar dard ka ilaj", "Neend nahi aati", "Sehatmand khuraak",
                        "Blood pressure kya hai", "Mera aakhri scan", "Warzish kaise karun"};
            default:
                return new String[] {"I have a fever", "Headache tips", "I cannot sleep", "Healthy diet",
                        "What is normal blood pressure", "My last scan", "How much water to drink"};
        }
    }

    /** Lower-case helper kept for callers that need a locale-safe compare. */
    static String lower(String s) { return s.toLowerCase(Locale.ROOT); }
}
