package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.color.MaterialColors;
import com.sehatscan360.app.R;

/** Small helpers that build the shared parts of the result screens (banner, tips, detail rows). */
public final class ResultUi {
    private ResultUi() {}

    public static int levelColor(Context c, String level) {
        return ContextCompat.getColor(c, ScanAdapter.colorFor(level));
    }

    /** Rounded, softly tinted banner in the colour of the level, with icon and text in that colour. */
    public static void banner(View box, ImageView icon, TextView label, String level, CharSequence text) {
        Context c = box.getContext();
        int color = levelColor(c, level);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ColorUtils.setAlphaComponent(color, 0x2A));
        bg.setStroke(dp(c, 1), ColorUtils.setAlphaComponent(color, 0x80));
        bg.setCornerRadius(dp(c, 16));
        box.setBackground(bg);
        icon.setImageResource(ScanAdapter.iconFor(level));
        icon.setColorFilter(color);
        label.setText(text);
        label.setTextColor(color);
    }

    /** Fills a vertical container with bullet lines. Hides it (and its title) when there is nothing to show. */
    public static void tips(LinearLayout box, View title, String[] tips) {
        box.removeAllViews();
        boolean any = tips != null && tips.length > 0;
        box.setVisibility(any ? View.VISIBLE : View.GONE);
        if (title != null) title.setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) return;
        Context c = box.getContext();
        int color = MaterialColors.getColor(box, com.google.android.material.R.attr.colorOnSurface);
        for (String t : tips) {
            TextView tv = new TextView(c);
            tv.setText("\u2022  " + t);
            tv.setTextColor(color);
            tv.setTextSize(14);
            tv.setLineSpacing(dp(c, 2), 1f);
            tv.setPadding(0, dp(c, 4), 0, dp(c, 4));
            box.addView(tv);
        }
    }

    /** Label on the left, value on the right, one row per pair. */
    public static void details(LinearLayout box, String[][] rows) {
        box.removeAllViews();
        boolean any = rows != null && rows.length > 0;
        box.setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) return;
        Context c = box.getContext();
        int muted = MaterialColors.getColor(box, com.google.android.material.R.attr.colorOnSurfaceVariant);
        int main = MaterialColors.getColor(box, com.google.android.material.R.attr.colorOnSurface);
        for (String[] r : rows) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(c, 4), 0, dp(c, 4));
            TextView k = new TextView(c);
            k.setText(r[0]);
            k.setTextColor(muted);
            k.setTextSize(13);
            row.addView(k, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView v = new TextView(c);
            v.setText(r[1]);
            v.setTextColor(main);
            v.setTextSize(13);
            v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
            row.addView(v);
            box.addView(row);
        }
    }

    public static int[] colors(Context c, int... colorRes) {
        int[] out = new int[colorRes.length];
        for (int i = 0; i < out.length; i++) out[i] = ContextCompat.getColor(c, colorRes[i]);
        return out;
    }

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
