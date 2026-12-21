package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

import java.util.Locale;

/**
 * A coloured range bar with a marker, e.g. heart rate zones or BMI bands.
 * edges has one more entry than colors; zone i runs from edges[i] to edges[i + 1].
 */
public class ZoneBarView extends View {
    private float[] edges = new float[]{0, 1};
    private int[] colors = new int[]{0xFF2E9E5B};
    private float value = Float.NaN;
    private float labelMult = 1f;
    private String labelSuffix = "";

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final float density;

    public ZoneBarView(Context c) { this(c, null); }

    public ZoneBarView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        density = c.getResources().getDisplayMetrics().density;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(11 * c.getResources().getDisplayMetrics().scaledDensity);
        ring.setStyle(Paint.Style.FILL);
        dot.setStyle(Paint.Style.FILL);
    }

    /** Sets the zones. colors are ARGB ints. */
    public void setZones(float[] edges, int[] colors) {
        if (edges == null || colors == null || edges.length != colors.length + 1 || colors.length == 0) return;
        this.edges = edges.clone();
        this.colors = colors.clone();
        invalidate();
    }

    /** Label scaling, e.g. 100 and "%" to show 0.35 as 35%. */
    public void setLabelFormat(float mult, String suffix) {
        labelMult = mult;
        labelSuffix = suffix == null ? "" : suffix;
        invalidate();
    }

    public void setValue(float v) {
        value = v;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int h = (int) (64 * density);
        setMeasuredDimension(resolveSize((int) (200 * density), wSpec), resolveSize(h, hSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float left = 12 * density, right = getWidth() - 12 * density;
        float barH = 14 * density, top = 22 * density;
        float min = edges[0], max = edges[edges.length - 1];
        if (right <= left || max <= min) return;
        float span = right - left;

        // zones, clipped to a rounded bar
        rect.set(left, top, right, top + barH);
        clip.reset();
        clip.addRoundRect(rect, barH / 2, barH / 2, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        for (int i = 0; i < colors.length; i++) {
            float x0 = left + span * (edges[i] - min) / (max - min);
            float x1 = left + span * (edges[i + 1] - min) / (max - min);
            fill.setColor(colors[i]);
            canvas.drawRect(x0, top, x1, top + barH, fill);
        }
        canvas.restore();

        // boundary numbers
        text.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant));
        for (int i = 1; i < edges.length - 1; i++) {
            float x = left + span * (edges[i] - min) / (max - min);
            canvas.drawText(format(edges[i]), x, top + barH + 16 * density, text);
        }

        // marker
        if (!Float.isNaN(value)) {
            float v = Math.max(min, Math.min(max, value));
            float x = left + span * (v - min) / (max - min);
            float cy = top + barH / 2;
            ring.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface));
            canvas.drawCircle(x, cy, 11 * density, ring);
            dot.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface));
            canvas.drawCircle(x, cy, 7 * density, dot);
        }
    }

    private String format(float edge) {
        float v = edge * labelMult;
        if (Math.abs(v - Math.round(v)) < 0.05f) return Math.round(v) + labelSuffix;
        return String.format(Locale.US, "%.1f", v) + labelSuffix;
    }
}
