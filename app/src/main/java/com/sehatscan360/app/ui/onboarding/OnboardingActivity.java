package com.sehatscan360.app.ui.onboarding;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.auth.SplashActivity;
import com.sehatscan360.app.util.Prefs;

/** Three short intro pages shown once on first launch. */
public class OnboardingActivity extends AppCompatActivity {
    private static final int[] ICONS = {R.drawable.ic_heart, R.drawable.ic_check, R.drawable.ic_cloud_off};
    private static final int[] TITLES = {R.string.onb1_title, R.string.onb2_title, R.string.onb3_title};
    private static final int[] BODIES = {R.string.onb1_body, R.string.onb2_body, R.string.onb3_body};

    private int page;
    private ImageView ivOnb;
    private TextView tvTitle, tvBody;
    private Button btnNext;
    private final ImageView[] dots = new ImageView[3];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        ivOnb = findViewById(R.id.ivOnb);
        tvTitle = findViewById(R.id.tvOnbTitle);
        tvBody = findViewById(R.id.tvOnbBody);
        btnNext = findViewById(R.id.btnNext);
        dots[0] = findViewById(R.id.dot0);
        dots[1] = findViewById(R.id.dot1);
        dots[2] = findViewById(R.id.dot2);
        if (savedInstanceState != null) page = Math.max(0, Math.min(2, savedInstanceState.getInt("page")));

        findViewById(R.id.btnSkip).setOnClickListener(v -> finishOnboarding());
        btnNext.setOnClickListener(v -> {
            if (page >= ICONS.length - 1) finishOnboarding();
            else { page++; show(); }
        });
        show();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("page", page);
    }

    private void show() {
        ivOnb.setImageResource(ICONS[page]);
        ivOnb.setColorFilter(androidx.core.content.ContextCompat.getColor(this, R.color.primary));
        tvTitle.setText(TITLES[page]);
        tvBody.setText(BODIES[page]);
        for (int i = 0; i < dots.length; i++) {
            dots[i].setImageResource(i == page ? R.drawable.bg_dot_on : R.drawable.bg_dot_off);
        }
        btnNext.setText(page == ICONS.length - 1 ? R.string.onb_start : R.string.onb_next);
    }

    private void finishOnboarding() {
        Prefs.setOnboarded(this);
        startActivity(new Intent(this, SplashActivity.class));
        finish();
    }
}
