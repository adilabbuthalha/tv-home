package io.home.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A tiny sun path: the sun sits where it really is today; at night, a small moon. */
public class MiniArc extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final float d;
    float frac = 0.5f; boolean night; int accent = Color.rgb(232, 211, 162);

    public MiniArc(Context c) { super(c); d = c.getResources().getDisplayMetrics().density; }

    /** frac = 0 at sunrise, 1 at sunset. */
    public void set(float frac, boolean night, int accent) {
        if (Math.abs(frac - this.frac) > 0.002f || night != this.night || accent != this.accent) {
            this.frac = Math.max(0, Math.min(1, frac)); this.night = night; this.accent = accent; invalidate();
        }
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), base = h - 3 * d, top = 4 * d;
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(1.2f * d);
        p.setColor(Color.argb(70, 255, 255, 255));
        c.drawLine(0, base, w, base, p);
        path.reset();
        for (int i = 0; i <= 40; i++) {
            float f = i / 40f, x = 3 * d + (w - 6 * d) * f;
            float y = base - (base - top) * (float) Math.sin(Math.PI * f);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        p.setColor(Color.argb(night ? 70 : 110, 255, 255, 255));
        p.setPathEffect(new android.graphics.DashPathEffect(new float[]{2 * d, 3 * d}, 0));
        c.drawPath(path, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        if (night) {
            float cx = w / 2, cy = top + 5 * d;
            Path moon = new Path();
            moon.addCircle(cx, cy, 5.5f * d, Path.Direction.CW);
            Path cut = new Path();
            cut.addCircle(cx + 2.6f * d, cy - 1.8f * d, 4.6f * d, Path.Direction.CW);
            moon.op(cut, Path.Op.DIFFERENCE);
            p.setColor(Color.rgb(240, 238, 230));
            c.drawPath(moon, p);
        } else {
            float x = 3 * d + (w - 6 * d) * frac;
            float y = base - (base - top) * (float) Math.sin(Math.PI * frac);
            p.setColor(Color.argb(70, Color.red(accent), Color.green(accent), Color.blue(accent)));
            c.drawCircle(x, y, 7 * d, p);
            p.setColor(accent);
            c.drawCircle(x, y, 4 * d, p);
        }
    }
}
