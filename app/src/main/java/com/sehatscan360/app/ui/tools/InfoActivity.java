package com.sehatscan360.app.ui.tools;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.CardUi;

/**
 * Offline reference screens driven by string arrays: first aid, emergency numbers, vaccination guide, myths and facts.
 * Each array item is "Title::Body". Tap a card to open it. For "emergency" the body is a phone number with a Call button.
 */
public class InfoActivity extends AppCompatActivity {
    public static final String KIND = "kind";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        String kind = getIntent().getStringExtra(KIND);
        if (kind == null) kind = "firstaid";
        String pkg = getPackageName();
        int titleId = getResources().getIdentifier("info_title_" + kind, "string", pkg);
        int introId = getResources().getIdentifier("info_intro_" + kind, "string", pkg);
        int arrId = getResources().getIdentifier("info_" + kind, "array", pkg);
        if (titleId != 0) ((TextView) findViewById(R.id.tvCTitle)).setText(titleId);
        if (introId != 0) ((TextView) findViewById(R.id.tvCIntro)).setText(introId);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        LinearLayout root = findViewById(R.id.cContent);
        if (arrId == 0) return;
        final java.util.List<View> cards = new java.util.ArrayList<>();
        final java.util.List<String> haystack = new java.util.ArrayList<>();
        String[] items = getResources().getStringArray(arrId);
        if (!"emergency".equals(kind) && items.length > 6) {
            final android.widget.EditText search = new android.widget.EditText(this);
            search.setHint(R.string.search_hint);
            search.setSingleLine(true);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
            sp.topMargin = CardUi.dp(this, 12);
            root.addView(search, sp);
            search.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(android.text.Editable e) {
                    String q = e.toString().trim().toLowerCase(java.util.Locale.ROOT);
                    for (int k = 0; k < cards.size(); k++) {
                        cards.get(k).setVisibility(q.isEmpty() || haystack.get(k).contains(q) ? View.VISIBLE : View.GONE);
                    }
                }
            });
        }
        for (String item : items) {
            int i = item.indexOf("::");
            if (i < 0) continue;
            String title = item.substring(0, i).trim(), body = item.substring(i + 2).trim().replace("\\n", "\n");
            if ("emergency".equals(kind)) {
                LinearLayout card = CardUi.card(this, root, title, null, 0);
                String[] parts = body.split("\\|");
                TextView num = CardUi.text(this, card, parts[0], 26, true, R.color.status_red, true);
                ((LinearLayout.LayoutParams) num.getLayoutParams()).topMargin = CardUi.dp(this, 4);
                if (parts.length > 1) CardUi.text(this, card, parts[1], 13, false, com.google.android.material.R.attr.colorOnSurfaceVariant, false);
                final String digits = parts[0].replaceAll("[^0-9+]", "");
                android.widget.Button call = CardUi.button(this, card, getString(R.string.info_call, parts[0]), false);
                call.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + digits))));
            } else {
                String vtag = "";
                if ("myths".equals(kind) && body.contains("\n")) vtag = body.substring(0, body.indexOf('\n')).trim() + ": ";
                final String shown = vtag + title;
                final LinearLayout card = CardUi.card(this, root, "\u25B8  " + shown, null, 0);
                final TextView head = (TextView) card.getChildAt(0);
                cards.add(card);
                haystack.add((title + " " + body).toLowerCase(java.util.Locale.ROOT));
                if ("myths".equals(kind)) {
                    String verdict = body.contains("\n") ? body.substring(0, body.indexOf('\n')).trim() : "";
                    boolean myth = verdict.contains("MYTH");
                    boolean fact = verdict.startsWith("TRUE") || verdict.startsWith("FACT");
                    head.setTextColor(getColor(myth ? R.color.status_red : fact ? R.color.status_green : R.color.status_amber));
                }
                final TextView tv = CardUi.text(this, card, body, 14, false, com.google.android.material.R.attr.colorOnSurface, false);
                ((LinearLayout.LayoutParams) tv.getLayoutParams()).topMargin = CardUi.dp(this, 8);
                tv.setVisibility(View.GONE);
                card.setOnClickListener(v -> {
                    boolean open = tv.getVisibility() == View.VISIBLE;
                    tv.setVisibility(open ? View.GONE : View.VISIBLE);
                    head.setText((open ? "\u25B8  " : "\u25BE  ") + shown);
                });
            }
        }
    }
}
