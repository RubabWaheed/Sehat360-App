package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

/** Small line chart of heart-rate values (oldest on the left). Draws its own grid and labels. */
public class TrendView extends View {
    private float[] values = new float[0];
    private float baseLo = 40, baseHi = 140, gridStep = 20;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    public TrendView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        int primary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary);
        int outline = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline);
        int onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);
        line.setColor(primary);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * d);
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setColor(primary);
        fill.setAlpha(36);
        dot.setColor(primary);
        grid.setColor(outline);
        grid.setStrokeWidth(1f * d);
        text.setColor(onSurface);
        text.setTextSize(11f * d);
    }

    /** Visible range and grid spacing (default 40 to 140 for heart rate). The range still grows to fit values. */
    public void setRange(float lo, float hi, float step) {
        baseLo = lo;
        baseHi = hi;
        gridStep = step > 0 ? step : 20;
        invalidate();
    }

    public void setValues(float[] v) {
        values = v == null ? new float[0] : v;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float left = 32f * d, right = 8f * d, top = 8f * d, bottom = 8f * d;
        float lo = baseLo, hi = baseHi;
        for (float v : values) { lo = Math.min(lo, v - 5); hi = Math.max(hi, v + 5); }
        for (float g = (float) (Math.ceil(lo / gridStep) * gridStep); g <= hi; g += gridStep) {
            float y = top + (hi - g) / (hi - lo) * (h - top - bottom);
            canvas.drawLine(left, y, w - right, y, grid);
            canvas.drawText(String.valueOf(Math.round(g)), 0, y + 4f * d, text);
        }
        if (values.length == 0) return;
        Path p = new Path(), area = new Path();
        float step = values.length > 1 ? (w - left - right) / (values.length - 1) : 0;
        for (int i = 0; i < values.length; i++) {
            float x = values.length > 1 ? left + i * step : (left + w - right) / 2;
            float y = top + (hi - values[i]) / (hi - lo) * (h - top - bottom);
            if (i == 0) { p.moveTo(x, y); area.moveTo(x, h - bottom); area.lineTo(x, y); }
            else { p.lineTo(x, y); area.lineTo(x, y); }
        }
        float lastX = values.length > 1 ? left + (values.length - 1) * step : (left + w - right) / 2;
        area.lineTo(lastX, h - bottom);
        area.close();
        canvas.drawPath(area, fill);
        canvas.drawPath(p, line);
        for (int i = 0; i < values.length; i++) {
            float x = values.length > 1 ? left + i * step : (left + w - right) / 2;
            float y = top + (hi - values[i]) / (hi - lo) * (h - top - bottom);
            canvas.drawCircle(x, y, 4f * d, dot);
        }
    }
}
