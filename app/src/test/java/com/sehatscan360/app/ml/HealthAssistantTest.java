package com.sehatscan360.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

public class HealthAssistantTest {
    static HealthAssistant a;

    @BeforeClass
    public static void load() throws Exception {
        try (Reader r = new InputStreamReader(new FileInputStream("src/main/assets/health_kb.txt"), StandardCharsets.UTF_8)) {
            a = HealthAssistant.parse(r);
        }
    }

    private static HealthAssistant.Reply ask(String q) { return a.answer(q, HealthAssistant.AUTO, HealthAssistant.EN, null); }

    @Test public void kbLoaded() { assertTrue(a.topicCount() >= 40); }

    @Test public void detectsLanguages() {
        assertEquals(HealthAssistant.EN, HealthAssistant.detect("I have a fever since yesterday"));
        assertEquals(HealthAssistant.RU, HealthAssistant.detect("mujhe bukhar hai"));
        assertEquals(HealthAssistant.UR, HealthAssistant.detect("مجھے بخار ہے"));
        assertEquals(HealthAssistant.RU, HealthAssistant.detect("Assalam o alaikum"));
    }

    @Test public void feverInThreeLanguages() {
        HealthAssistant.Reply e = ask("I have a fever, what should I do?");
        HealthAssistant.Reply r = ask("mujhe bukhar hai kya karun");
        HealthAssistant.Reply u = ask("مجھے بخار ہے");
        assertEquals("fever", e.topic); assertEquals(HealthAssistant.EN, e.lang);
        assertEquals("fever", r.topic); assertEquals(HealthAssistant.RU, r.lang);
        assertEquals("fever", u.topic); assertEquals(HealthAssistant.UR, u.lang);
        assertTrue(u.text.matches("(?s).*[\\u0600-\\u06FF].*"));
        assertTrue(!r.text.matches("(?s).*[\\u0600-\\u06FF].*"));
    }

    @Test public void emergencyFirst() {
        assertTrue(ask("I have chest pain and fever").urgent);
        assertTrue(ask("seene mein dard hai").urgent);
        assertTrue(ask("مجھے سینے میں درد ہے").urgent);
        assertTrue(ask("I want to die").urgent);
        assertTrue(ask("I want to die").text.length() > 40);
    }

    @Test public void forcedLanguageWins() {
        HealthAssistant.Reply u = a.answer("headache", HealthAssistant.UR, HealthAssistant.EN, null);
        assertEquals(HealthAssistant.UR, u.lang);
        assertEquals("headache", u.topic);
    }

    @Test public void commonTopics() {
        String[][] cases = {
                {"how much water should i drink", "water"}, {"neend nahi aati", "sleep"}, {"sugar high hai", "diabetes"},
                {"high blood pressure diet", "hypertension"}, {"qabz ka ilaj", "constipation"},
                {"what is normal heart rate", "heartrate"}, {"ڈینگی کی علامات", "dengue"},
                {"hello", "_greeting"}, {"shukriya", "_thanks"}, {"who are you", "_who"},
                {"heart scan kaise karte hain", "_app_scans"}, {"khansi aur nazla", "cough"}};
        for (String[] c : cases) assertEquals(c[0], c[1], ask(c[0]).topic);
    }

    @Test public void nonsenseFallsBack() { assertEquals("_fallback", ask("qwxz asdf").topic); }

    @Test public void shortKeyNotSubstring() { // "tap" must not match inside "laptop"
        assertTrue(!"fever".equals(ask("my laptop is slow").topic));
    }

    @Test public void personalAnswers() {
        assertTrue(ask("my last scan").text.contains("scan"));
        HealthAssistant.Ctx c = new HealthAssistant.Ctx();
        c.scans = 3; c.bpm = 120; c.lastType = "heart"; c.lastLevel = "amber"; c.lastDaysAgo = 0;
        HealthAssistant.Reply r = a.answer("meri dhadkan", HealthAssistant.AUTO, HealthAssistant.EN, c);
        assertEquals("_personal", r.topic);
        assertTrue(r.text.contains("120"));
        HealthAssistant.Reply u = a.answer("میری دھڑکن", HealthAssistant.AUTO, HealthAssistant.EN, c);
        assertTrue(u.text.matches("(?s).*[\\u0600-\\u06FF].*") && u.text.contains("120"));
    }

    @Test public void everyTopicHasAllThreeLanguages() throws Exception {
        for (String q : new String[] {"fever", "cough", "sleep", "stress", "diet", "dengue", "asthma", "jaundice", "children"}) {
            for (int l : new int[] {HealthAssistant.EN, HealthAssistant.RU, HealthAssistant.UR}) {
                assertTrue(q + l, a.answer(q, l, l, null).text.length() > 30);
            }
        }
    }

    @Test public void newTopicsAnswerInThreeLanguages() throws Exception {
        String[][] q = {{"loose motion", "ORS"}, {"kamar dard", "doctor"}, {"sunnah foods", "kalonji"},
                {"detox drink", "liver"}, {"khichdi recipe", "khichdi"}, {"gharelu ilaj", "Home care"},
                {"food diary", "score"}, {"overthinking", "worry"}, {"allergic reaction", "1122"}, {"ghabrahat", "breath"}, {"hair fall", "iron"}};
        for (String[] t : q) {
            for (int l : new int[] {HealthAssistant.EN, HealthAssistant.RU, HealthAssistant.UR}) {
                String txt = a.answer(t[0], l, l, null).text;
                assertTrue(t[0] + l, txt.length() > 40);
            }
            assertTrue(t[0], a.answer(t[0], HealthAssistant.EN, HealthAssistant.EN, null).text.toLowerCase().contains(t[1].toLowerCase()));
        }
    }
}
