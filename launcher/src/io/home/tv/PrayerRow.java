package io.home.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.View;

/**
 * Today's prayer times as one quiet row of type on the wallpaper.
 * A hairline underneath fills (in the accent) as the day passes;
 * the next prayer is lit in the accent with the time left beneath it.
 */
public class PrayerRow extends View {
    final float d;
    final Paint name = new Paint(Paint.ANTI_ALIAS_FLAG), time = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    long[] t; long now; int next = -1; String left = ""; int accent = Color.rgb(232, 211, 162);

    public PrayerRow(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        for (Paint p : new Paint[]{name, time, small}) {
            p.setTextAlign(Paint.Align.CENTER);
            p.setShadowLayer(5 * d, 0, d, Color.argb(130, 0, 0, 0));
        }
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setTextSize(10.5f * d); name.setLetterSpacing(0.16f);
        small.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        small.setTextSize(11.5f * d);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    public void set(long[] today, long now, int nextIdx, String left, int accent) {
        boolean changed = t == null || now / 30000 != this.now / 30000 || nextIdx != next || accent != this.accent;
        t = today; this.now = now; next = nextIdx; this.left = left; this.accent = accent;
        if (changed) invalidate();
    }

    float xOf(int i) { return getWidth() * (i + 0.5f) / 6f; }

    @Override protected void onDraw(Canvas c) {
        if (t == null) return;
        float w = getWidth(), ly = 50 * d;

        // hairline + elapsed fill
        line.setStrokeWidth(1f * d);
        line.setShader(null);
        line.setColor(Color.argb(55, 255, 255, 255));
        c.drawLine(xOf(0), ly, xOf(5), ly, line);
        float fx;
        if (now <= t[0]) fx = xOf(0);
        else if (now >= t[5]) fx = xOf(5);
        else {
            int i = 0; while (i < 5 && now >= t[i + 1]) i++;
            fx = xOf(i) + (xOf(i + 1) - xOf(i)) * (now - t[i]) / (float) (t[i + 1] - t[i]);
        }
        line.setStrokeWidth(1.6f * d);
        line.setShader(new LinearGradient(xOf(0), 0, fx, 0,
                Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent)), accent, Shader.TileMode.CLAMP));
        if (fx > xOf(0)) c.drawLine(xOf(0), ly, fx, ly, line);
        line.setShader(null);
        if (now > t[0] && now < t[5]) {
            line.setColor(Color.WHITE);
            c.drawCircle(fx, ly, 2.6f * d, line);
        }

        for (int i = 0; i < 6; i++) {
            float x = xOf(i);
            boolean passed = t[i] <= now, isNext = i == next, sunrise = i == 1;
            int col = isNext ? accent : passed ? Color.argb(120, 255, 255, 255) : Color.argb(230, 255, 255, 255);
            name.setColor(isNext ? accent : passed ? Color.argb(100, 255, 255, 255) : Color.argb(170, 255, 255, 255));
            c.drawText(PrayerTimes.NAMES[i].toUpperCase(), x, 12 * d, name);
            time.setColor(col);
            time.setTypeface(Typeface.create(isNext ? "sans-serif" : "sans-serif-light", Typeface.NORMAL));
            time.setTextSize((sunrise ? 17 : 20) * d);
            c.drawText(DateFormat.format("h:mm", t[i]).toString(), x, 38 * d, time);
            if (isNext && !left.isEmpty()) {
                small.setColor(accent);
                c.drawText(left, x, 68 * d, small);
            }
        }
    }
}
