package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.sehatscan360.app.R;

/**
 * Draws the "tumbling E" optotype as 5 equal blocks (3 bars and a spine) so it is exactly square.
 * The size is set in millimetres and converted with the screen's real pixel density.
 * direction: 0 = opens right, 1 = opens down, 2 = opens left, 3 = opens up.
 */
public class TumblingEView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float sizeMm = 10f;
    private int direction;

    public TumblingEView(Context c, AttributeSet a) {
        super(c, a);
        paint.setColor(ContextCompat.getColor(c, R.color.onSurfaceText));
    }

    public void set(float mm, int dir) {
        sizeMm = mm;
        direction = dir;
        invalidate();
    }

    /** Physical pixels per millimetre (uses the larger of the two reported densities' average). */
    public static float pxPerMm(Context c) {
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        float dpi = (m.xdpi > 50 && m.ydpi > 50) ? (m.xdpi + m.ydpi) / 2f : 160f * m.density;
        return dpi / 25.4f;
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.max(2f, sizeMm * pxPerMm(getContext()));
        float u = s / 5f;                    // one block
        c.save();
        c.translate(getWidth() / 2f, getHeight() / 2f);
        c.rotate(direction * 90f);           // 0 deg = opens to the right
        c.translate(-s / 2f, -s / 2f);
        c.drawRect(0, 0, u, s, paint);                   // spine on the left
        c.drawRect(0, 0, s, u, paint);                   // top bar
        c.drawRect(0, 2 * u, s, 3 * u, paint);           // middle bar
        c.drawRect(0, 4 * u, s, 5 * u, paint);           // bottom bar
        c.restore();
    }
}
