package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Amsler grid: 20 x 20 squares with a dot in the middle, used to notice wavy or missing lines in the centre of vision. */
public class AmslerView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG), bg = new Paint();

    public AmslerView(Context c) { this(c, null); }

    public AmslerView(Context c, AttributeSet a) {
        super(c, a);
        bg.setColor(0xFFFFFFFF);
        line.setColor(0xFF000000);
        line.setStrokeWidth(2f * c.getResources().getDisplayMetrics().density / 1.5f);
        dot.setColor(0xFF000000);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int s = MeasureSpec.getSize(w);
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight());
        c.drawRect(0, 0, s, s, bg);
        float step = s / 20f;
        for (int i = 0; i <= 20; i++) {
            c.drawLine(i * step, 0, i * step, s, line);
            c.drawLine(0, i * step, s, i * step, line);
        }
        c.drawCircle(s / 2f, s / 2f, step * 0.35f, dot);
    }
}
