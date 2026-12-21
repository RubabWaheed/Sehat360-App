package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.CardUi;
import com.sehatscan360.app.util.Prefs;

import java.util.Random;

/** Digit-span memory game: remember a number, type it back, it gets one digit longer each round. */
public class MemoryActivity extends AppCompatActivity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private TextView big, status;
    private EditText answer;
    private android.widget.Button go;
    private LinearLayout root;
    private int digits = 3;
    private String target = "";
    private boolean waiting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvCTitle)).setText(R.string.mem_title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(R.string.mem_intro);
        root = findViewById(R.id.cContent);
        long best = Prefs.lng(this, "mem_best");
        status = CardUi.text(this, root, best > 0 ? getString(R.string.mem_best, (int) best) : "", 14, false, com.google.android.material.R.attr.colorOnSurfaceVariant, false);
        big = CardUi.text(this, root, "", 44, true, com.google.android.material.R.attr.colorPrimary, false);
        big.setGravity(Gravity.CENTER);
        big.setPadding(0, CardUi.dp(this, 36), 0, CardUi.dp(this, 36));
        answer = new EditText(this);
        answer.setInputType(InputType.TYPE_CLASS_NUMBER);
        answer.setGravity(Gravity.CENTER);
        answer.setTextSize(24);
        answer.setHint(R.string.mem_type);
        answer.setVisibility(android.view.View.GONE);
        root.addView(answer);
        go = CardUi.button(this, root, getString(R.string.mem_start), false);
        go.setOnClickListener(v -> {
            if (waiting) check(); else startRound();
        });
    }

    private void startRound() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits; i++) sb.append(rnd.nextInt(10));
        target = sb.toString();
        big.setText(target);
        answer.setText("");
        answer.setVisibility(android.view.View.GONE);
        go.setEnabled(false);
        status.setText(getString(R.string.mem_round, digits));
        h.postDelayed(() -> {
            big.setText("?");
            answer.setVisibility(android.view.View.VISIBLE);
            answer.requestFocus();
            go.setText(R.string.mem_submit);
            go.setEnabled(true);
            waiting = true;
        }, 700L + digits * 450L);
    }

    private void check() {
        waiting = false;
        if (answer.getText().toString().trim().equals(target)) {
            digits++;
            big.setText("\u2713");
            go.setText(R.string.mem_next);
            status.setText(getString(R.string.mem_right));
        } else {
            int reached = digits - 1;
            long best = Prefs.lng(this, "mem_best");
            if (reached > best) Prefs.put(this, "mem_best", (long) reached);
            big.setText(target);
            String note = reached >= 8 ? getString(R.string.mem_great) : reached >= 6 ? getString(R.string.mem_good) : getString(R.string.mem_avg);
            status.setText(getString(R.string.mem_over, reached) + "\n" + note);
            go.setText(R.string.mem_again);
            digits = 3;
        }
        answer.setVisibility(android.view.View.GONE);
    }

    @Override
    protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
