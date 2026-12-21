package com.sehatscan360.app.ui.history;

import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.CardUi;

/** Hosts the scan history list (moved out of the bottom bar so Wellness could get its own tab). */
public class HistoryActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CardUi.colorAttr(this, android.R.attr.colorBackground));
        android.widget.Button back = new android.widget.Button(this, null, 0,
                com.google.android.material.R.style.Widget_Material3_Button_TextButton);
        back.setText(R.string.back);
        back.setOnClickListener(v -> finish());
        root.addView(back, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        FrameLayout holder = new FrameLayout(this);
        holder.setId(R.id.historyHolder);
        root.addView(holder, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction().replace(R.id.historyHolder, new HistoryFragment()).commit();
        }
    }
}
