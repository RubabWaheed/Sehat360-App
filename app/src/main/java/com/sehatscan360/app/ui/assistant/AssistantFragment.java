package com.sehatscan360.app.ui.assistant;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.ml.GeminiClient;
import com.sehatscan360.app.ml.HealthAssistant;
import com.sehatscan360.app.util.Net;
import com.sehatscan360.app.util.Prefs;
import com.sehatscan360.app.util.Session;

import org.json.JSONObject;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Chat with the Sehat Assistant: offline guide by default, optional Smart mode with the person's own key. */
public class AssistantFragment extends Fragment {
    private static final class Msg {
        final boolean user, urgent;
        final String text;

        Msg(boolean user, String text, boolean urgent) {
            this.user = user;
            this.text = text;
            this.urgent = urgent;
        }
    }

    // Survives switching tabs; cleared when the process ends or the person taps "Clear chat".
    private static final List<Msg> CHAT = new ArrayList<>();
    private static int lastLang = HealthAssistant.EN;

    private static HealthAssistant kb;
    private HealthAssistant.Ctx ctx = new HealthAssistant.Ctx();
    private String scanSummary = "";
    private ChatAdapter adapter;
    private RecyclerView rv;
    private EditText etMsg;
    private ChipGroup chipSuggest;
    private TextView tvMode;
    private boolean busy;

    private final androidx.activity.result.ActivityResultLauncher<android.content.Intent> micLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                    res -> {
                        if (res.getResultCode() != android.app.Activity.RESULT_OK || res.getData() == null) return;
                        ArrayList<String> r = res.getData().getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
                        if (r != null && !r.isEmpty() && isAdded()) ask(r.get(0));
                    });

    private void listen() {
        int f = forcedLang();
        int l = f != 0 ? f : lastLang;
        android.content.Intent i = new android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, l == 3 ? "ur-PK" : l == 2 ? "en-IN" : "en-US");
        i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, getString(R.string.ai_mic_prompt));
        try {
            micLauncher.launch(i);
        } catch (Exception e) {
            android.widget.Toast.makeText(requireContext(), R.string.ai_mic_missing, android.widget.Toast.LENGTH_LONG).show();
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_assistant, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        rv = v.findViewById(R.id.rvChat);
        etMsg = v.findViewById(R.id.etMsg);
        chipSuggest = v.findViewById(R.id.chipSuggest);
        tvMode = v.findViewById(R.id.tvAiMode);

        adapter = new ChatAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        rv.setLayoutManager(lm);
        rv.setAdapter(adapter);

        ChipGroup lang = v.findViewById(R.id.chipLang);
        int saved = Prefs.aiLang(requireContext());
        lang.check(saved == 1 ? R.id.chipEn : saved == 2 ? R.id.chipRu : saved == 3 ? R.id.chipUr : R.id.chipAuto);
        lang.setOnCheckedStateChangeListener((g, ids) -> {
            int id = ids.isEmpty() ? R.id.chipAuto : ids.get(0);
            int l = id == R.id.chipEn ? 1 : id == R.id.chipRu ? 2 : id == R.id.chipUr ? 3 : 0;
            Prefs.setAiLang(requireContext(), l);
            fillSuggestions();
        });

        v.findViewById(R.id.btnSend).setOnClickListener(x -> send());
        v.findViewById(R.id.btnMic).setOnClickListener(x -> listen());
        etMsg.setOnEditorActionListener((tv, action, ev) -> {
            if (action == EditorInfo.IME_ACTION_SEND) { send(); return true; }
            return false;
        });
        v.findViewById(R.id.btnAiSettings).setOnClickListener(x ->
                AssistantSettingsDialog.show(requireContext(), this::updateMode, () -> {
                    CHAT.clear();
                    adapter.notifyDataSetChanged();
                    greetIfEmpty();
                }));

        updateMode();
        fillSuggestions();
        loadKnowledgeAndScans();
    }

    private void updateMode() {
        boolean smart = !Prefs.aiKey(requireContext()).isEmpty();
        tvMode.setText(smart ? R.string.ai_mode_smart : R.string.ai_mode_offline);
    }

    private int forcedLang() { return Prefs.aiLang(requireContext()); }

    private void fillSuggestions() {
        chipSuggest.removeAllViews();
        int f = forcedLang();
        int l = f != 0 ? f : lastLang;
        for (String s : HealthAssistant.suggestions(l)) {
            Chip c = new Chip(requireContext());
            c.setText(s);
            c.setOnClickListener(x -> ask(s));
            chipSuggest.addView(c);
        }
    }

    /** Loads the knowledge base and the person's scans off the main thread. */
    private void loadKnowledgeAndScans() {
        android.content.Context app = requireContext().getApplicationContext();
        String uid = Session.uid();
        AppDatabase.IO.execute(() -> {
            try {
                if (kb == null) {
                    try (InputStreamReader r = new InputStreamReader(
                            app.getAssets().open("health_kb.txt"), StandardCharsets.UTF_8)) {
                        kb = HealthAssistant.parse(r);
                    }
                }
                List<ScanEntity> all = AppDatabase.get(app).scanDao().allActive(uid);
                buildContext(all);
            } catch (Exception ignored) {
                // the assistant shows a plain error when asked and kb is still null
            }
            if (isAdded()) requireActivity().runOnUiThread(this::greetIfEmpty);
        });
    }

    private void buildContext(List<ScanEntity> all) {
        HealthAssistant.Ctx c = new HealthAssistant.Ctx();
        StringBuilder sum = new StringBuilder();
        c.scans = all.size();
        if (!all.isEmpty()) {
            ScanEntity last = all.get(0);
            c.lastType = last.type;
            c.lastLevel = last.level;
            c.lastDaysAgo = (int) ((System.currentTimeMillis() - last.createdAt) / 86400000L);
        }
        for (ScanEntity s : all) {
            if (c.bpm == 0 && "heart".equals(s.type)) {
                try {
                    c.bpm = (int) Math.round(new JSONObject(s.metricsJson).optDouble("bpm", 0));
                } catch (Exception ignored) { /* no bpm in this scan */ }
            }
        }
        for (int i = 0; i < Math.min(5, all.size()); i++) {
            ScanEntity s = all.get(i);
            if (sum.length() > 0) sum.append("; ");
            sum.append(s.type).append(" (").append(s.level).append(")");
            if ("heart".equals(s.type) && c.bpm > 0 && i == 0) sum.append(" ").append(c.bpm).append(" bpm");
        }
        ctx = c;
        scanSummary = sum.toString();
    }

    private void greetIfEmpty() {
        if (!CHAT.isEmpty() || kb == null) return;
        HealthAssistant.Reply r = kb.answer("hello", forcedLang(), lastLang, null);
        CHAT.add(new Msg(false, r.text, false));
        adapter.notifyDataSetChanged();
        rv.scrollToPosition(CHAT.size() - 1);
    }

    private void send() {
        String q = etMsg.getText().toString().trim();
        if (q.isEmpty()) return;
        etMsg.setText("");
        ask(q);
    }

    private void ask(String q) {
        if (busy) return;
        if (kb == null) {
            CHAT.add(new Msg(false, getString(R.string.ai_not_ready), false));
            adapter.notifyItemInserted(CHAT.size() - 1);
            return;
        }
        CHAT.add(new Msg(true, q, false));
        adapter.notifyItemInserted(CHAT.size() - 1);
        rv.scrollToPosition(CHAT.size() - 1);

        HealthAssistant.Reply offline = kb.answer(q, forcedLang(), lastLang, ctx);
        lastLang = offline.lang;
        String key = Prefs.aiKey(requireContext());
        boolean smart = !key.isEmpty() && !offline.urgent && !"_personal".equals(offline.topic)
                && Net.isOnline(requireContext());
        if (!smart) {
            addBot(offline.text, offline.urgent);
            fillSuggestions();
            return;
        }

        busy = true;
        CHAT.add(new Msg(false, getString(R.string.ai_thinking), false));
        adapter.notifyItemInserted(CHAT.size() - 1);
        rv.scrollToPosition(CHAT.size() - 1);
        List<GeminiClient.Turn> turns = new ArrayList<>();
        for (Msg m : CHAT) {
            if (m.text.equals(getString(R.string.ai_thinking))) continue; // skip the placeholder
            turns.add(new GeminiClient.Turn(m.user ? "user" : "model", m.text));
        }
        // the model needs the conversation to start with a user turn
        while (!turns.isEmpty() && !"user".equals(turns.get(0).role)) turns.remove(0);
        String model = Prefs.aiModel(requireContext());
        String share = Prefs.aiShare(requireContext()) ? scanSummary : "";
        int lang = offline.lang;
        String failTpl = getString(R.string.ai_smart_failed, "%s");
        String thinking = getString(R.string.ai_thinking);
        AppDatabase.IO.execute(() -> {
            String out;
            try {
                out = GeminiClient.ask(key, model, lang, share, turns);
            } catch (GeminiClient.GeminiException e) {
                out = offline.text + "\n\n" + String.format(failTpl, e.getMessage());
            }
            final String text = out;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                busy = false;
                if (!CHAT.isEmpty() && thinking.equals(CHAT.get(CHAT.size() - 1).text)) CHAT.remove(CHAT.size() - 1);
                CHAT.add(new Msg(false, text, false));
                adapter.notifyDataSetChanged();
                if (isAdded()) {
                    rv.scrollToPosition(CHAT.size() - 1);
                    fillSuggestions();
                }
            });
        });
    }

    private void addBot(String text, boolean urgent) {
        CHAT.add(new Msg(false, text, urgent));
        adapter.notifyDataSetChanged();
        rv.scrollToPosition(CHAT.size() - 1);
    }

    private static final class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.VH> {
        static final class VH extends RecyclerView.ViewHolder {
            final TextView tv;

            VH(View v) {
                super(v);
                tv = v.findViewById(R.id.tvMsg);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_chat, p, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int i) {
            Msg m = CHAT.get(i);
            h.tv.setText(m.text);
            h.tv.setBackgroundResource(m.user ? R.drawable.bg_bubble_user
                    : m.urgent ? R.drawable.bg_bubble_alert : R.drawable.bg_bubble_bot);
            int color = m.user ? h.tv.getContext().getColor(R.color.onPrimary)
                    : h.tv.getContext().getColor(m.urgent ? R.color.onWarning : R.color.onSurfaceText);
            h.tv.setTextColor(color);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) h.tv.getLayoutParams();
            lp.gravity = m.user ? Gravity.END : Gravity.START;
            h.tv.setLayoutParams(lp);
        }

        @Override
        public int getItemCount() { return CHAT.size(); }
    }
}
