package io.home.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Thin progress ring with an optional value + unit in the middle. */
public class RingView extends View {
    final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG), small = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF box = new RectF();
    float progress;
    String value = "", unit = "";
    ValueAnimator anim;

    public RingView(Context c) {
        super(c);
        track.setStyle(Paint.Style.STROKE); track.setColor(Color.argb(46, 255, 255, 255));
        arc.setStyle(Paint.Style.STROKE); arc.setStrokeCap(Paint.Cap.ROUND); arc.setColor(Color.rgb(232, 211, 162));
        big.setColor(Color.WHITE); big.setTextAlign(Paint.Align.CENTER);
        big.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        small.setColor(Color.argb(160, 255, 255, 255)); small.setTextAlign(Paint.Align.CENTER);
        small.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        small.setLetterSpacing(0.12f);
    }

    public void setProgress(float p) { progress = Math.max(0, Math.min(1, p)); invalidate(); }
    public void setCenter(String v, String u) {
        if (!v.equals(value) || !u.equals(unit)) { value = v; unit = u; invalidate(); }
    }
    public void animateTo(float target, long ms) {
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(progress, target);
        anim.setDuration(ms);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> setProgress((float) a.getAnimatedValue()));
        anim.start();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), s = Math.min(w, h);
        float stroke = Math.max(2f, s * 0.055f);
        track.setStrokeWidth(stroke); arc.setStrokeWidth(stroke);
        float pad = stroke / 2 + 1;
        box.set((w - s) / 2 + pad, (h - s) / 2 + pad, (w + s) / 2 - pad, (h + s) / 2 - pad);
        c.drawOval(box, track);
        if (progress > 0) c.drawArc(box, -90, 360 * progress, false, arc);
        if (!value.isEmpty()) {
            big.setTextSize(s * (unit.isEmpty() ? 0.34f : 0.3f));
            small.setTextSize(s * 0.1f);
            float cy = h / 2 + (unit.isEmpty() ? big.getTextSize() * 0.35f : big.getTextSize() * 0.12f);
            c.drawText(value, w / 2, cy, big);
            if (!unit.isEmpty()) c.drawText(unit.toUpperCase(), w / 2, cy + small.getTextSize() * 1.6f, small);
        }
    }
}
