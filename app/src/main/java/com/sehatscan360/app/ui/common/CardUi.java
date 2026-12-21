package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sehatscan360.app.R;

/** Small helpers to build titled cards in code (used by the guide screens). */
public final class CardUi {
    private CardUi() {}

    public static int dp(Context c, int v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    public static TextView text(Context c, ViewGroup parent, CharSequence s, int sp, boolean bold, int colorAttrOrRes, boolean isRes) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setTextColor(isRes ? c.getColor(colorAttrOrRes) : colorAttr(c, colorAttrOrRes));
        t.setLineSpacing(dp(c, 2), 1f);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        parent.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    public static int colorAttr(Context c, int attr) {
        android.util.TypedValue tv = new android.util.TypedValue();
        c.getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }

    /** A rounded card with an optional title and body. Returns the card so more views can be added. */
    public static LinearLayout card(Context c, ViewGroup parent, String title, CharSequence body, int accentColorRes) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_row);
        card.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 12);
        parent.addView(card, lp);
        if (title != null && !title.isEmpty()) {
            if (accentColorRes != 0) text(c, card, title, 16, true, accentColorRes, true);
            else text(c, card, title, 16, true, com.google.android.material.R.attr.colorOnSurface, false);
        }
        if (body != null && body.length() > 0) {
            TextView t = text(c, card, body, 14, false, com.google.android.material.R.attr.colorOnSurface, false);
            ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = dp(c, 6);
        }
        return card;
    }

    public static void sectionLabel(Context c, ViewGroup parent, String s) {
        TextView t = text(c, parent, s, 12, true, com.google.android.material.R.attr.colorPrimary, false);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = dp(c, 20);
    }

    public static Chip toggle(Context c, ChipGroup group, String label, boolean checked) {
        Chip chip = new Chip(c);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(checked);
        group.addView(chip);
        return chip;
    }

    public static View spacer(Context c, ViewGroup parent, int dpH) {
        View v = new View(c);
        parent.addView(v, new LinearLayout.LayoutParams(1, dp(c, dpH)));
        return v;
    }

    public static android.widget.Button button(Context c, ViewGroup parent, String label, boolean outlined) {
        android.widget.Button b = new android.widget.Button(c, null, 0, outlined
                ? com.google.android.material.R.style.Widget_Material3_Button_OutlinedButton
                : com.google.android.material.R.style.Widget_Material3_Button);
        b.setText(label);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 52));
        lp.topMargin = dp(c, 12);
        parent.addView(b, lp);
        return b;
    }
}
