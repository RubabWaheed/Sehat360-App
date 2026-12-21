package com.sehatscan360.app.ml;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Optional "Smart mode": asks Google's Gemini with the person's OWN free API key.
 * Runs on a background thread (call from AppDatabase.IO). Any failure throws {@link GeminiException}
 * and the screen falls back to the offline guide. Network path is not covered by unit tests.
 */
public final class GeminiClient {
    public static final String DEFAULT_MODEL = "gemini-2.5-flash";
    private static final String[] FALLBACKS = {"gemini-2.0-flash", "gemini-flash-latest"};

    public static final class GeminiException extends Exception {
        public final int code;

        public GeminiException(String m, int code) {
            super(m);
            this.code = code;
        }
    }

    /** One chat turn. role is "user" or "model". */
    public static final class Turn {
        public final String role, text;

        public Turn(String role, String text) {
            this.role = role;
            this.text = text;
        }
    }

    private GeminiClient() {}

    static String systemPrompt(int lang, String scanSummary) {
        String l = lang == HealthAssistant.UR ? "Reply in Urdu script (اردو)."
                : lang == HealthAssistant.RU ? "Reply in Roman Urdu (Urdu written in English letters)."
                : "Reply in simple English. If the user writes Urdu or Roman Urdu, reply in that language.";
        String s = "You are Sehat Assistant inside a health-awareness app used mainly in Pakistan. " + l
                + " Give short, practical, general health information (max about 150 words, simple words, a few bullet points)."
                + " You are not a doctor: never diagnose, never give medicine doses, and say when to see a doctor."
                + " For emergencies (chest pain, trouble breathing, fainting, severe bleeding, stroke signs, poisoning) tell the user to call 1122 or go to a hospital immediately."
                + " If the user talks about self-harm, respond kindly and urge them to contact a trusted person or local helpline now."
                + " Refuse non-health requests politely.";
        if (scanSummary != null && !scanSummary.isEmpty()) {
            s += " The user's recent in-app scan results (rough estimates, not diagnoses): " + scanSummary;
        }
        return s;
    }

    /** Sends the conversation and returns the model's text. */
    public static String ask(String apiKey, String model, int lang, String scanSummary, List<Turn> history)
            throws GeminiException {
        if (apiKey == null || apiKey.trim().isEmpty()) throw new GeminiException("No API key", 0);
        String m = model == null || model.trim().isEmpty() ? DEFAULT_MODEL : model.trim();
        GeminiException last = null;
        String[] tries = new String[1 + FALLBACKS.length];
        tries[0] = m;
        System.arraycopy(FALLBACKS, 0, tries, 1, FALLBACKS.length);
        for (String name : tries) {
            try {
                return call(apiKey.trim(), name, lang, scanSummary, history);
            } catch (GeminiException e) {
                last = e;
                if (e.code != 404) break; // only a missing model is worth retrying with another one
            }
        }
        throw last;
    }

    private static String call(String key, String model, int lang, String scan, List<Turn> history)
            throws GeminiException {
        HttpURLConnection c = null;
        try {
            JSONObject body = new JSONObject();
            body.put("systemInstruction", new JSONObject().put("parts",
                    new JSONArray().put(new JSONObject().put("text", systemPrompt(lang, scan)))));
            JSONArray contents = new JSONArray();
            int from = Math.max(0, history.size() - 10);
            for (int i = from; i < history.size(); i++) {
                Turn t = history.get(i);
                contents.put(new JSONObject().put("role", t.role).put("parts",
                        new JSONArray().put(new JSONObject().put("text", t.text))));
            }
            body.put("contents", contents);
            body.put("generationConfig", new JSONObject().put("temperature", 0.4).put("maxOutputTokens", 600));

            URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent");
            c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(30000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("x-goog-api-key", key);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = c.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            String resp = read(in);
            if (code < 200 || code >= 300) {
                String msg = "HTTP " + code;
                try {
                    msg = new JSONObject(resp).getJSONObject("error").optString("message", msg);
                } catch (Exception ignore) { /* keep generic message */ }
                throw new GeminiException(msg, code);
            }
            JSONObject root = new JSONObject(resp);
            JSONArray cands = root.optJSONArray("candidates");
            if (cands == null || cands.length() == 0) throw new GeminiException("Empty answer (blocked?)", 200);
            JSONArray parts = cands.getJSONObject(0).getJSONObject("content").getJSONArray("parts");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) sb.append(parts.getJSONObject(i).optString("text"));
            String out = sb.toString().trim();
            if (out.isEmpty()) throw new GeminiException("Empty answer", 200);
            return out;
        } catch (GeminiException e) {
            throw e;
        } catch (Exception e) {
            throw new GeminiException(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), -1);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        if (in == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }
}
