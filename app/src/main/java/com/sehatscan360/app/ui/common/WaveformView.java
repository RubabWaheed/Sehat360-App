package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.sehatscan360.app.R;

/** Draws a glowing green pulse line from an array of values. */
public class WaveformView extends View {
    private float[] data = new float[0];
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public WaveformView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        int green = ContextCompat.getColor(c, R.color.glow);
        float d = c.getResources().getDisplayMetrics().density;
        line.setColor(green);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * d);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        glow.set(line);
        glow.setStrokeWidth(8f * d);
        glow.setAlpha(60);
    }

    public void setData(float[] values) {
        data = values == null ? new float[0] : values;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (data.length < 2) return;
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (float v : data) { min = Math.min(min, v); max = Math.max(max, v); }
        float range = Math.max(max - min, 1e-3f);
        float w = getWidth(), h = getHeight(), pad = h * 0.1f;
        path.reset();
        for (int i = 0; i < data.length; i++) {
            float x = w * i / (data.length - 1);
            float y = h - pad - (data[i] - min) / range * (h - 2 * pad);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        canvas.drawPath(path, glow);
        canvas.drawPath(path, line);
    }
}
