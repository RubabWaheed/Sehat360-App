package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.AmslerView;
import com.sehatscan360.app.ui.common.CardUi;

/** Amsler grid self-test for the centre of vision, one eye at a time. Screening only. */
public class AmslerActivity extends AppCompatActivity {
    private LinearLayout out;
    private ChipGroup eye;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cards);
        findViewById(R.id.btnBackC).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvCTitle)).setText(R.string.am_title);
        ((TextView) findViewById(R.id.tvCIntro)).setText(R.string.am_intro);
        LinearLayout root = findViewById(R.id.cContent);

        CardUi.card(this, root, getString(R.string.am_how), getString(R.string.am_steps), 0);
        eye = new ChipGroup(this);
        eye.setSingleSelection(true);
        eye.setSelectionRequired(true);
        String[] e = {getString(R.string.am_right), getString(R.string.am_left)};
        for (int i = 0; i < 2; i++) {
            Chip c = new Chip(this);
            c.setText(e[i]);
            c.setCheckable(true);
            c.setId(3000 + i);
            eye.addView(c);
            if (i == 0) c.setChecked(true);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = CardUi.dp(this, 12);
        root.addView(eye, lp);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, -2);
        gp.topMargin = CardUi.dp(this, 8);
        root.addView(new AmslerView(this), gp);

        CardUi.sectionLabel(this, root, getString(R.string.am_q));
        android.widget.Button ok = CardUi.button(this, root, getString(R.string.am_ok), false);
        android.widget.Button bad = CardUi.button(this, root, getString(R.string.am_bad), true);
        out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        root.addView(out);
        ok.setOnClickListener(v -> result(false));
        bad.setOnClickListener(v -> result(true));
    }

    private void result(boolean bad) {
        out.removeAllViews();
        String which = eye.getCheckedChipId() == 3000 ? getString(R.string.am_right) : getString(R.string.am_left);
        if (bad) {
            CardUi.card(this, out, getString(R.string.am_bad_t, which), getString(R.string.am_bad_b), R.color.status_red);
        } else {
            CardUi.card(this, out, getString(R.string.am_ok_t, which), getString(R.string.am_ok_b), R.color.status_green);
        }
    }
}
