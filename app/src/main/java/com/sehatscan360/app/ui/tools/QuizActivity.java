package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.Quizzes;
import com.sehatscan360.app.ui.common.CardUi;
import com.sehatscan360.app.util.Prefs;

import java.time.LocalDate;

/** Runs one self-check questionnaire (stress, sleep, diabetes, heart, hydration, posture). Kept on this phone. */
public class QuizActivity extends AppCompatActivity {
    private Quizzes.Quiz quiz;
    private ChipGroup[] groups;
    private LinearLayout root, out;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        root = findViewById(R.id.cContent);
        quiz = Quizzes.get(getIntent().getStringExtra("kind"));
        ((TextView) findViewById(R.id.tvCTitle)).setText(quiz.title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(quiz.intro);

        String last = Prefs.str(this, "quiz_" + quiz.id);
        if (!last.isEmpty()) {
            String[] p = last.split("\\|");
            if (p.length == 3) CardUi.card(this, root, getString(R.string.q_last), p[2] + " (" + p[0] + " of " + p[1] + ")", 0);
        }
        groups = new ChipGroup[quiz.questions.size()];
        for (int i = 0; i < groups.length; i++) {
            Quizzes.Q q = quiz.questions.get(i);
            LinearLayout card = CardUi.card(this, root, (i + 1) + ". " + q.text, null, 0);
            ChipGroup g = new ChipGroup(this);
            g.setSingleSelection(true);
            for (int k = 0; k < q.options.length; k++) {
                Chip c = new Chip(this);
                c.setText(q.options[k]);
                c.setCheckable(true);
                c.setId(2000 + k);
                g.addView(c);
            }
            card.addView(g);
            groups[i] = g;
        }
        android.widget.Button b = CardUi.button(this, root, getString(R.string.q_see), false);
        b.setOnClickListener(v -> finishQuiz());
        out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        root.addView(out);
    }

    private void finishQuiz() {
        int[] a = new int[groups.length];
        for (int i = 0; i < a.length; i++) {
            int id = groups[i].getCheckedChipId();
            if (id == View.NO_ID) {
                Toast.makeText(this, getString(R.string.q_answer_all, i + 1), Toast.LENGTH_SHORT).show();
                return;
            }
            a[i] = id - 2000;
        }
        Quizzes.Result r = Quizzes.score(quiz, a);
        Prefs.put(this, "quiz_" + quiz.id, r.score + "|" + r.max + "|" + r.headline);
        out.removeAllViews();
        int col = r.level == 0 ? R.color.status_green : r.level == 1 ? R.color.status_amber : R.color.status_red;
        LinearLayout c = CardUi.card(this, out, r.headline + " (" + r.score + " of " + r.max + ")", r.advice, col);
        StringBuilder sb = new StringBuilder();
        for (String t : r.tips) sb.append("\u2022 ").append(t).append('\n');
        CardUi.card(this, out, getString(R.string.q_next), sb.toString().trim(), 0);
        CardUi.card(this, out, null, getString(R.string.q_note), 0);
        out.post(() -> {
            View p = (View) root.getParent();
            if (p instanceof android.widget.ScrollView) {
                ((android.widget.ScrollView) p).smoothScrollTo(0, root.getTop() + out.getTop() - CardUi.dp(this, 60));
            }
        });
    }
}
