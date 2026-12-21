package com.sehatscan360.app.ui.achievements;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.ui.common.ResultUi;
import com.sehatscan360.app.util.Session;

import java.util.List;

/** Shows every badge with its progress. */
public class AchievementsActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_achievements);
        findViewById(R.id.btnBackAwards).setOnClickListener(v -> finish());
        final String uid = Session.uid();
        AppDatabase.IO.execute(() -> {
            List<ScanEntity> scans = AppDatabase.get(getApplicationContext()).scanDao().allActive(uid);
            List<Achievements.Badge> badges = Achievements.compute(scans);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                show(badges);
            });
        });
    }

    private void show(List<Achievements.Badge> badges) {
        ((TextView) findViewById(R.id.tvAwardsProgress)).setText(
                getString(R.string.awards_progress, Achievements.unlockedCount(badges), badges.size()));
        LinearLayout list = findViewById(R.id.awardsList);
        list.removeAllViews();
        int main = MaterialColors.getColor(list, com.google.android.material.R.attr.colorOnSurface);
        int muted = MaterialColors.getColor(list, com.google.android.material.R.attr.colorOnSurfaceVariant);
        int green = getColor(R.color.status_green);
        for (Achievements.Badge b : badges) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(ResultUi.dp(this, 14), ResultUi.dp(this, 12), ResultUi.dp(this, 14), ResultUi.dp(this, 12));
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setCornerRadius(ResultUi.dp(this, 16));
            bg.setColor(MaterialColors.getColor(list, com.google.android.material.R.attr.colorSurface));
            bg.setStroke(ResultUi.dp(this, 1), b.unlocked() ? green
                    : MaterialColors.getColor(list, com.google.android.material.R.attr.colorOutline));
            row.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = ResultUi.dp(this, 10);
            row.setLayoutParams(lp);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView title = new TextView(this);
            title.setText(b.titleRes);
            title.setTextColor(main);
            title.setTextSize(16);
            title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
            top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView state = new TextView(this);
            state.setText(b.unlocked() ? getString(R.string.aw_unlocked) : getString(R.string.aw_locked, b.have, b.need));
            state.setTextColor(b.unlocked() ? green : muted);
            state.setTextSize(13);
            top.addView(state);
            row.addView(top);

            TextView desc = new TextView(this);
            desc.setText(b.descRes);
            desc.setTextColor(muted);
            desc.setTextSize(13);
            row.addView(desc);

            LinearProgressIndicator bar = new LinearProgressIndicator(this);
            bar.setMax(100);
            bar.setProgress(b.have * 100 / b.need);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            bp.topMargin = ResultUi.dp(this, 8);
            row.addView(bar, bp);
            list.addView(row);
        }
    }
}
