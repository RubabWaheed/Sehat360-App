package com.sehatscan360.app.ui.about;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;

/** Plain, honest description of what each scan uses and how well it was measured. */
public class AboutAiActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about_ai);
        findViewById(R.id.btnBackAbout).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvAboutBody)).setText(R.string.about_ai_body);
    }
}
