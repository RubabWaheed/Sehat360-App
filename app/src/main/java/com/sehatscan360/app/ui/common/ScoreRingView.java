package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.sehatscan360.app.R;

/** Circular progress ring with the score in the middle; shows "--" when there is no score. */
public class ScoreRingView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG),
            text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private int score = -1;

    public ScoreRingView(Context c, AttributeSet a) {
        super(c, a);
        float d = c.getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(9 * d);
        track.setColor(ContextCompat.getColor(c, R.color.outline));
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(9 * d);
        arc.setStrokeCap(Paint.Cap.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(true);
        text.setTextSize(26 * d);
        text.setColor(ContextCompat.getColor(c, R.color.onSurfaceText));
    }

    public void setScore(int s) {
        score = s;
        int color = s < 0 ? R.color.outline : s >= 80 ? R.color.status_green : s >= 60 ? R.color.status_amber : R.color.status_red;
        arc.setColor(ContextCompat.getColor(getContext(), color));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float pad = track.getStrokeWidth();
        box.set(pad, pad, getWidth() - pad, getHeight() - pad);
        c.drawArc(box, 0, 360, false, track);
        if (score >= 0) c.drawArc(box, -90, 360f * score / 100f, false, arc);
        String t = score < 0 ? "--" : String.valueOf(score);
        c.drawText(t, getWidth() / 2f, getHeight() / 2f - (text.descent() + text.ascent()) / 2f, text);
    }
}
